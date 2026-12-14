package dev.dynamicisland

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Update(val version: String, val apkUrl: String, val notes: String)

/**
 * Checks the GitHub release of this port and installs its APK,
 * like Updater.cs does for the Windows exe.
 */
object Updater {
    const val REPO = "DmitryLegend/DynamicIslandAndroid"
    private const val Api = "https://api.github.com/repos/$REPO/releases/latest"

    suspend fun check(current: String): Update? = withContext(Dispatchers.IO) {
        val json = JSONObject(get(Api) ?: throw IOException("GitHub did not answer"))
        val tag = json.getString("tag_name").removePrefix("v")
        if (compare(tag, current) <= 0) return@withContext null

        var apk = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) {
                    apk = asset.getString("browser_download_url")
                    break
                }
            }
        }
        if (apk.isEmpty()) return@withContext null
        Update(tag, apk, json.optString("body"))
    }

    suspend fun download(context: Context, update: Update, onPercent: (Int) -> Unit): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(context.cacheDir, "update.apk")
                val connection = URL(update.apkUrl).openConnection() as HttpURLConnection
                try {
                    connection.instanceFollowRedirects = true
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 20_000
                    val total = connection.contentLengthLong
                    connection.inputStream.use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                done += read
                                if (total > 0) onPercent((done * 100 / total).toInt())
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                target
            }.getOrNull()
        }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    private fun compare(a: String, b: String): Int {
        val left = a.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val right = b.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(left.size, right.size)) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return l - r
        }
        return 0
    }

    private fun get(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "DynamicIslandAndroid/1.0")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode != 200) null
            else connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
