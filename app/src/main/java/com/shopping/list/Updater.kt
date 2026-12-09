package com.shopping.list

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates the app straight from the GitHub "latest" release.
 * CI publishes two files there: ShoppingList.apk and version.json ({"versionCode", "versionName"}).
 */
object Updater {
    private const val BASE =
        "https://github.com/96380086a-create/shopping-list-android/releases/download/latest/"

    data class Remote(val versionCode: Long, val versionName: String)

    fun installedVersion(context: Context): Pair<Long, String> {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        return code to (info.versionName ?: "")
    }

    suspend fun fetchRemote(): Remote = withContext(Dispatchers.IO) {
        val json = JSONObject(open("version.json").inputStream.bufferedReader().use { it.readText() })
        Remote(json.getLong("versionCode"), json.getString("versionName"))
    }

    /** Downloads the APK into the cache, reporting progress 0..1. */
    suspend fun download(context: Context, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "ShoppingList.apk")
        val conn = open("ShoppingList.apk")
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    done += n
                    if (total > 0) onProgress(done.toFloat() / total)
                }
            }
        }
        target
    }

    /** Android asks once per app before it may install other APKs. */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Hands the APK to the system installer, which shows its own confirmation screen. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun open(name: String): HttpURLConnection {
        // github.com redirects release downloads to its file host; HttpURLConnection follows
        // https→https redirects on its own.
        val conn = URL(BASE + name).openConnection() as HttpURLConnection
        conn.useCaches = false
        conn.setRequestProperty("Cache-Control", "no-cache")
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "ShoppingList-Android")
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IllegalStateException("השרת החזיר שגיאה $code")
        }
        return conn
    }
}
