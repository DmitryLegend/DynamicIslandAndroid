package dev.dynamicisland

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Fetches synchronized lyrics from LRCLIB, the main catalogue the Windows
 * LyricsService queries. Uses the platform JSON parser, so no extra dependency.
 */
object LyricsClient {
    private const val SearchUrl = "https://lrclib.net/api/search?"
    private val stamp = Regex("""\[(\d+):(\d+(?:\.\d+)?)\]""")

    suspend fun find(title: String, artist: String, durationMs: Long): List<Lyric>? =
        withContext(Dispatchers.IO) {
            try {
                val query = "track_name=" + URLEncoder.encode(title, "UTF-8") +
                    (if (artist.isNotEmpty()) "&artist_name=" + URLEncoder.encode(artist, "UTF-8") else "")
                val results = JSONArray(get(SearchUrl + query) ?: return@withContext null)
                var best: Pair<Double, String>? = null
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val synced = item.optString("syncedLyrics")
                    if (synced.isBlank()) continue
                    val duration = item.optDouble("duration", 0.0) * 1000
                    val gap = if (durationMs > 0 && duration > 0) kotlin.math.abs(duration - durationMs) else 0.0
                    if (best == null || gap < best.first) best = gap to synced
                }
                val found = best?.takeIf { it.first < 5000 || durationMs <= 0 }?.second
                    ?: return@withContext null
                parse(found).takeIf { it.isNotEmpty() }
            } catch (ex: Exception) {
                Log.w("LyricsClient", "No lyrics", ex)
                null
            }
        }

    fun indexAt(lines: List<Lyric>, positionMs: Long): Int {
        var index = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) index = i else break
        }
        return index
    }

    private fun parse(lrc: String): List<Lyric> {
        val lines = mutableListOf<Lyric>()
        for (raw in lrc.lineSequence()) {
            val stamps = stamp.findAll(raw).toList()
            if (stamps.isEmpty()) continue
            val text = raw.replace(stamp, "").trim()
            if (text.isEmpty()) continue
            for (match in stamps) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toDoubleOrNull() ?: continue
                lines += Lyric(minutes * 60_000 + (seconds * 1000).toLong(), text)
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun get(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "DynamicIslandAndroid/1.0")
            if (connection.responseCode != 200) null
            else connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
