package com.shopping.list

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.SSLException
import kotlin.math.sqrt

/** Which speech engine the microphone button uses. */
enum class VoiceEngine(val id: String, val title: String, val description: String) {
    Device(
        "device", "Google – בתוך האפליקציה",
        "זיהוי ישירות בשורת ההוספה. אם הורדת את חבילת העברית של גוגל – עובד גם בלי אינטרנט, ולכן גם בנטפרי.",
    ),
    Dialog(
        "dialog", "Google – חלון זיהוי",
        "חלון הזיהוי הרגיל של גוגל. דורש שאפליקציית Google תוכל להתחבר לאינטרנט.",
    ),
    Cloud(
        "cloud", "Google Cloud – עם מפתח API",
        "האפליקציה מקליטה ושולחת בעצמה לשרתי Google Cloud, דרך תעודת האבטחה של נטפרי שמובנית בה. דורש מפתח API.",
    );

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: Device
    }
}

sealed interface VoiceState {
    data object Idle : VoiceState
    /** [level] is the microphone loudness, 0..1, for the button animation. */
    data class Listening(val level: Float) : VoiceState
    data object Working : VoiceState
}

const val HEBREW = "he-IL"

fun recognizeIntent(prompt: Boolean): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, HEBREW)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, HEBREW)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        .apply { if (prompt) putExtra(RecognizerIntent.EXTRA_PROMPT, "מה להוסיף לרשימה?") }

/**
 * Runs speech recognition for the add bar. Call [start] and [stop] from the main thread.
 * Results and errors arrive through the callbacks; [state] drives the microphone button.
 */
class VoiceInput(private val context: Context, private val scope: CoroutineScope) {

    var state by mutableStateOf<VoiceState>(VoiceState.Idle)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var cloudJob: Job? = null
    @Volatile private var stopRequested = false

    val isActive: Boolean get() = state != VoiceState.Idle

    fun startDevice(onPartial: (String) -> Unit, onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("לא נמצא במכשיר שירות זיהוי דיבור. התקן או עדכן את אפליקציית Google, או בחר מנוע אחר בהגדרות.")
            return
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { state = VoiceState.Listening(0f) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                if (state is VoiceState.Listening) state = VoiceState.Listening(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { state = VoiceState.Working }
            override fun onError(error: Int) {
                finishDevice()
                onError(deviceErrorMessage(error))
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                finishDevice()
                if (text.isBlank()) onError("לא זוהה דיבור. נסה שוב.") else onResult(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onPartial)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        state = VoiceState.Listening(0f)
        r.startListening(
            recognizeIntent(prompt = false)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                // Uses the downloaded Hebrew pack when there is one – no network needed.
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        )
    }

    private fun finishDevice() {
        state = VoiceState.Idle
        recognizer?.destroy()
        recognizer = null
    }

    fun startCloud(apiKey: String, onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (apiKey.isBlank()) {
            onError("לא הוגדר מפתח API ל‑Google Cloud. הוסף אותו בהגדרות ← זיהוי דיבור.")
            return
        }
        stopRequested = false
        cloudJob?.cancel()
        cloudJob = scope.launch {
            try {
                state = VoiceState.Listening(0f)
                val pcm = withContext(Dispatchers.IO) { record { level -> state = VoiceState.Listening(level) } }
                if (pcm == null) {
                    state = VoiceState.Idle
                    onError("לא נשמע דיבור. נסה שוב.")
                    return@launch
                }
                state = VoiceState.Working
                val text = withContext(Dispatchers.IO) { cloudRecognize(apiKey, pcm) }
                state = VoiceState.Idle
                if (text.isBlank()) onError("לא זוהה דיבור. נסה שוב.") else onResult(text)
            } catch (e: Exception) {
                state = VoiceState.Idle
                if (e !is kotlinx.coroutines.CancellationException) onError(cloudErrorMessage(e))
            }
        }
    }

    /** Ends listening; whatever was said so far is still recognized. */
    fun stop() {
        recognizer?.stopListening()
        stopRequested = true
    }

    fun destroy() {
        cloudJob?.cancel()
        recognizer?.destroy()
        recognizer = null
        state = VoiceState.Idle
    }

    // ---------- Cloud engine ----------

    /**
     * Records 16 kHz mono PCM until the speaker pauses (or [stop], or 15 s).
     * Returns null when nothing but silence was heard.
     */
    @SuppressLint("MissingPermission") // checked by the caller before starting
    private suspend fun record(onLevel: (Float) -> Unit): ByteArray? {
        val rate = 16_000
        val chunk = rate / 10 // 100 ms
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, chunk * 4),
        )
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            throw IOException("mic")
        }
        val out = ByteArrayOutputStream()
        val buf = ShortArray(chunk)
        var heard = false
        var quiet = 0
        var chunks = 0
        rec.startRecording()
        try {
            while (kotlin.coroutines.coroutineContext.isActive && !stopRequested && chunks < 150) {
                val n = rec.read(buf, 0, chunk)
                if (n <= 0) continue
                chunks++
                var sum = 0.0
                for (i in 0 until n) {
                    val s = buf[i].toInt()
                    sum += (s * s).toDouble()
                    out.write(s and 0xFF)
                    out.write((s shr 8) and 0xFF)
                }
                val rms = sqrt(sum / n)
                onLevel((rms / 3000.0).toFloat().coerceIn(0f, 1f))
                if (rms > 700) { heard = true; quiet = 0 } else quiet++
                if (heard && quiet >= 13) break   // ~1.3 s pause after speaking
                if (!heard && chunks >= 60) break // 6 s of silence
            }
        } finally {
            rec.stop()
            rec.release()
        }
        return if (heard) out.toByteArray() else null
    }

    private fun cloudRecognize(apiKey: String, pcm: ByteArray): String {
        val body = JSONObject()
            .put(
                "config",
                JSONObject()
                    .put("encoding", "LINEAR16")
                    .put("sampleRateHertz", 16_000)
                    .put("languageCode", HEBREW)
                    .put("maxAlternatives", 1),
            )
            .put("audio", JSONObject().put("content", Base64.encodeToString(pcm, Base64.NO_WRAP)))
            .toString()
        val url = URL("https://speech.googleapis.com/v1/speech:recognize?key=" + URLEncoder.encode(apiKey.trim(), "UTF-8"))
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("X-Android-Package", context.packageName)
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw CloudError(code, text)
            val results = JSONObject(text).optJSONArray("results") ?: return ""
            return buildString {
                for (i in 0 until results.length()) {
                    val alt = results.getJSONObject(i).optJSONArray("alternatives")?.optJSONObject(0) ?: continue
                    append(alt.optString("transcript"))
                }
            }.trim()
        } finally {
            conn.disconnect()
        }
    }

    private class CloudError(val code: Int, val body: String) : Exception("HTTP $code")

    private fun cloudErrorMessage(e: Exception): String = when (e) {
        is CloudError -> when (e.code) {
            400 -> if (e.body.contains("API key", ignoreCase = true)) "מפתח ה‑API לא תקין. בדוק אותו בהגדרות." else "גוגל דחתה את הבקשה (400)."
            401, 403 -> "המפתח לא מורשה. ודא שהפעלת את Cloud Speech-to-Text API בפרויקט, ושאין למפתח הגבלות שחוסמות את האפליקציה."
            429 -> "חרגת ממכסת השימוש של Google Cloud. נסה שוב מאוחר יותר."
            else -> "שגיאה משרת גוגל (${e.code})."
        }
        is SSLException -> "בעיית אישור אבטחה מול גוגל. אם אתה בנטפרי, ודא שתעודת נטפרי מותקנת בטלפון."
        is IOException -> if (e.message == "mic") "לא ניתן לפתוח את המיקרופון." else "אין חיבור לשרתי Google Cloud. ייתכן שהאתר חסום בסינון – אפשר לבקש מנטפרי לפתוח את speech.googleapis.com."
        else -> e.message ?: "שגיאה לא ידועה"
    }

    private fun deviceErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER, 11 /* ERROR_SERVER_DISCONNECTED */ ->
            "אין גישה לשרתי גוגל. כדי לזהות בלי אינטרנט (גם בנטפרי), הורד את חבילת העברית: הגדרות ← זיהוי דיבור."
        12 /* ERROR_LANGUAGE_NOT_SUPPORTED */, 13 /* ERROR_LANGUAGE_UNAVAILABLE */ ->
            "עברית עדיין לא זמינה במכשיר. הורד את חבילת העברית: הגדרות ← זיהוי דיבור."
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "לא זוהה דיבור. נסה שוב."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "אין הרשאה למיקרופון."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "שירות הזיהוי תפוס. נסה שוב בעוד רגע."
        SpeechRecognizer.ERROR_CLIENT -> "הזיהוי הופסק."
        else -> "שגיאה בזיהוי הדיבור ($error)."
    }
}

/**
 * Asks Google to download the offline Hebrew speech pack (Android 13+), otherwise opens the
 * system voice-input settings where it can be downloaded by hand. Returns a message to show.
 */
fun downloadHebrewPack(context: Context): String {
    if (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
        try {
            val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            r.triggerModelDownload(recognizeIntent(prompt = false))
            // The download continues in Google's service; release our handle shortly after.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ r.destroy() }, 5_000)
            return "הבקשה נשלחה. אם מופיעה הודעה של גוגל – אשר את ההורדה. ההורדה ממשיכה ברקע."
        } catch (_: Exception) {
            // Fall through to the settings screen.
        }
    }
    return try {
        context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        "במסך שנפתח: זיהוי דיבור של Google ← שפות / זיהוי דיבור אופליין ← עברית ← הורדה."
    } catch (_: Exception) {
        "פתח את אפליקציית Google ← הגדרות ← קול ← זיהוי דיבור אופליין, והורד עברית."
    }
}
