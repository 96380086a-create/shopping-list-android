package com.shopping.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import javax.net.ssl.SSLException

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val remote: Updater.Remote) : UpdateState
    data object NeedsPermission : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    data class Ready(val apk: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

private fun friendlyError(e: Throwable): String = when (e) {
    is SSLException -> "בעיית אישור אבטחה. אם אתה גולש דרך נטפרי, ודא שתעודת האבטחה של נטפרי מותקנת בטלפון."
    is IOException -> "אין חיבור לשרת העדכונים. בדוק את החיבור לאינטרנט ונסה שוב."
    else -> e.message ?: "שגיאה לא ידועה"
}

@Composable
fun SettingsDialog(
    styleName: String,
    fontName: String,
    voiceName: String,
    onOpenStyle: () -> Unit,
    onOpenFont: () -> Unit,
    onOpenVoice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (installedCode, installedName) = remember { Updater.installedVersion(context) }
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }

    fun startDownload() {
        if (!Updater.canInstall(context)) {
            state = UpdateState.NeedsPermission
            return
        }
        scope.launch {
            state = UpdateState.Downloading(0f)
            state = try {
                val apk = Updater.download(context) { p -> state = UpdateState.Downloading(p) }
                Updater.install(context, apk)
                UpdateState.Ready(apk)
            } catch (e: Exception) {
                UpdateState.Failed(friendlyError(e))
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (state !is UpdateState.Downloading) onDismiss() },
        modifier = Modifier.padding(vertical = 8.dp),
        title = { Text("הגדרות") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                // Look & background
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenStyle)
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("עיצוב ורקע", fontWeight = FontWeight.Medium)
                        Text(styleName, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null)
                }

                // Font
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenFont)
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "א",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(24.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("גופן", fontWeight = FontWeight.Medium)
                        Text(fontName, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null)
                }

                // Speech recognition
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenVoice)
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        androidx.compose.ui.res.painterResource(R.drawable.ic_mic),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("זיהוי דיבור", fontWeight = FontWeight.Medium)
                        Text(voiceName, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null)
                }

                HorizontalDivider()

                // Updates
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("עדכון גרסה", fontWeight = FontWeight.Medium)
                        Text(
                            "גרסה מותקנת: $installedName",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when (val s = state) {
                    UpdateState.Idle -> Button(
                        onClick = {
                            scope.launch {
                                state = UpdateState.Checking
                                state = try {
                                    val remote = Updater.fetchRemote()
                                    if (remote.versionCode > installedCode) UpdateState.Available(remote)
                                    else UpdateState.UpToDate
                                } catch (e: Exception) {
                                    UpdateState.Failed(friendlyError(e))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("בדוק עדכונים") }

                    UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("בודק ב‑GitHub…")
                    }

                    UpdateState.UpToDate -> Text("✓ יש לך את הגרסה העדכנית ביותר", color = MaterialTheme.colorScheme.primary)

                    is UpdateState.Available -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("נמצאה גרסה חדשה: ${s.remote.versionName}", fontWeight = FontWeight.Medium)
                        Button(onClick = { startDownload() }, modifier = Modifier.fillMaxWidth()) {
                            Text("הורד והתקן")
                        }
                    }

                    UpdateState.NeedsPermission -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "כדי להתקין את העדכון צריך לאשר פעם אחת \"התקנת אפליקציות לא מוכרות\" עבור רשימת קניות. אחרי האישור חזור לכאן ולחץ שוב.",
                            fontSize = 13.sp,
                        )
                        OutlinedButton(
                            onClick = { Updater.openInstallPermissionSettings(context) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("פתח הגדרת הרשאה") }
                        Button(onClick = { startDownload() }, modifier = Modifier.fillMaxWidth()) {
                            Text("אישרתי – הורד והתקן")
                        }
                    }

                    is UpdateState.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("מוריד… ${(s.progress * 100).toInt()}%")
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                    }

                    is UpdateState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ההורדה הסתיימה. אשר את ההתקנה במסך שנפתח.", fontSize = 13.sp)
                        OutlinedButton(
                            onClick = { Updater.install(context, s.apk) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("פתח שוב את ההתקנה") }
                    }

                    is UpdateState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        OutlinedButton(
                            onClick = { state = UpdateState.Idle },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("נסה שוב") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = state !is UpdateState.Downloading) { Text("סגור") }
        },
    )
}

@Composable
fun VoiceDialog(
    engine: VoiceEngine,
    cloudKey: String,
    onEngine: (VoiceEngine) -> Unit,
    onCloudKey: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var key by remember { mutableStateOf(cloudKey) }
    var packMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            onCloudKey(key)
            onDismiss()
        },
        title = { Text("זיהוי דיבור") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                VoiceEngine.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onEngine(option) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        androidx.compose.material3.RadioButton(selected = option == engine, onClick = { onEngine(option) })
                        Column(Modifier.weight(1f).padding(top = 10.dp)) {
                            Text(option.title, fontWeight = FontWeight.Medium)
                            Text(option.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
                        }
                    }
                }

                HorizontalDivider()

                when (engine) {
                    VoiceEngine.Device -> {
                        Text("עבודה ללא אינטרנט / בנטפרי", fontWeight = FontWeight.Medium)
                        Text(
                            "מורידים פעם אחת את חבילת העברית של גוגל, ומאז הזיהוי נעשה בתוך הטלפון בלי לפנות לשרתים.",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        OutlinedButton(
                            onClick = { packMessage = downloadHebrewPack(context) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("הורד חבילת עברית") }
                        packMessage?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, lineHeight = 16.sp) }
                    }

                    VoiceEngine.Dialog -> Text(
                        "אם החלון של גוגל מציג שגיאת רשת בנטפרי – עבור לאפשרות הראשונה והורד את חבילת העברית.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )

                    VoiceEngine.Cloud -> {
                        androidx.compose.material3.OutlinedTextField(
                            value = key,
                            onValueChange = { key = it.trim() },
                            label = { Text("מפתח API") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "איך משיגים מפתח: console.cloud.google.com ← פרויקט חדש ← APIs & Services ← הפעלת Cloud Speech-to-Text API ← Credentials ← Create credentials ← API key. " +
                                "השירות דורש חשבון חיוב בגוגל; 60 הדקות הראשונות בכל חודש ללא תשלום. המפתח נשמר רק בטלפון.",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onCloudKey(key)
                onDismiss()
            }) { Text("שמור") }
        },
    )
}
