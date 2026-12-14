package dev.dynamicisland

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class ShelfItem(val id: Long, val name: String, val path: String, val mime: String)

/**
 * Files shared into the app, copied into private storage and listed on the island shelf.
 * The Android counterpart of the Windows shelf (MainWindow.Shelf.cs).
 */
class Shelf(private val context: Context) {
    private val prefs = context.getSharedPreferences("shelf", Context.MODE_PRIVATE)
    private val folder = File(context.filesDir, "shelf").apply { mkdirs() }

    fun items(): List<ShelfItem> = read().filter { File(it.path).exists() }

    fun add(uris: List<Uri>): Int {
        val list = read().toMutableList()
        var added = 0
        for (uri in uris) {
            val item = copy(uri) ?: continue
            list += item
            added++
        }
        write(list)
        return added
    }

    fun remove(item: ShelfItem) {
        File(item.path).delete()
        write(read().filterNot { it.id == item.id })
    }

    private fun copy(uri: Uri): ShelfItem? {
        val id = System.currentTimeMillis() * 1000 + (0..999).random()
        val name = displayName(uri)
        val safe = name.replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
        val file = File(folder, "$id-$safe")
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { from ->
                file.outputStream().use { to ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = from.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MaxBytes) throw IOException("Shelf file is too large")
                        to.write(buffer, 0, read)
                    }
                }
            }
            ShelfItem(id, name, file.absolutePath, context.contentResolver.getType(uri) ?: mimeOf(name))
        } catch (_: Exception) {
            file.delete()
            null
        }
    }

    private fun displayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) return cursor.getString(column)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    private fun read(): List<ShelfItem> = try {
        val array = JSONArray(prefs.getString("items", "[]"))
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ShelfItem(item.optLong("id"), item.optString("name"), item.optString("path"), item.optString("mime"))
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun write(items: List<ShelfItem>) {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("name", item.name)
                    .put("path", item.path)
                    .put("mime", item.mime),
            )
        }
        prefs.edit().putString("items", array.toString()).apply()
    }

    private fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "mp3" -> "audio/mpeg"
        "pdf" -> "application/pdf"
        "txt", "md", "log" -> "text/plain"
        "json" -> "application/json"
        "zip" -> "application/zip"
        "apk" -> "application/vnd.android.package-archive"
        else -> "application/octet-stream"
    }

    private companion object {
        const val MaxBytes = 200L * 1024 * 1024
    }
}
