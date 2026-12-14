package dev.dynamicisland

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class Sky { Clear, Cloudy, Overcast, Fog, Rain, Snow, Storm }

data class WeatherHour(val at: Int, val degrees: Int, val sky: Sky, val night: Boolean)

data class WeatherReport(
    val degrees: Int,
    val feels: Int,
    val wind: Int,
    val sky: Sky,
    val night: Boolean,
    val hours: List<WeatherHour>,
)

/**
 * Open-Meteo forecast for the current place, like WeatherService.cs on Windows.
 * Coordinates are rounded to hundredths before they leave the device.
 */
object WeatherClient {
    private const val Url = "https://api.open-meteo.com/v1/forecast" +
        "?current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,is_day" +
        "&hourly=temperature_2m,weather_code,is_day&forecast_hours=6&wind_speed_unit=ms&timezone=auto"

    suspend fun fetch(latitude: Double, longitude: Double): WeatherReport? = withContext(Dispatchers.IO) {
        try {
            val lat = Math.round(latitude * 100) / 100.0
            val lon = Math.round(longitude * 100) / 100.0
            val root = JSONObject(get("$Url&latitude=$lat&longitude=$lon"))
            val current = root.getJSONObject("current")
            val hourly = root.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val degrees = hourly.getJSONArray("temperature_2m")
            val codes = hourly.getJSONArray("weather_code")
            val days = hourly.getJSONArray("is_day")

            val hours = mutableListOf<WeatherHour>()
            for (i in 1 until times.length()) {
                if (hours.size == 5) break
                val at = times.getString(i).substringAfter('T').take(2).toIntOrNull() ?: continue
                hours += WeatherHour(at, Math.round(degrees.getDouble(i)).toInt(), skyOf(codes.getInt(i)), days.getInt(i) == 0)
            }
            WeatherReport(
                degrees = Math.round(current.getDouble("temperature_2m")).toInt(),
                feels = Math.round(current.getDouble("apparent_temperature")).toInt(),
                wind = Math.round(current.getDouble("wind_speed_10m")).toInt(),
                sky = skyOf(current.getInt("weather_code")),
                night = current.getInt("is_day") == 0,
                hours = hours,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun skyOf(code: Int): Sky = when {
        code <= 1 -> Sky.Clear
        code == 2 -> Sky.Cloudy
        code == 3 -> Sky.Overcast
        code == 45 || code == 48 -> Sky.Fog
        code in 71..77 || code == 85 || code == 86 -> Sky.Snow
        code >= 95 -> Sky.Storm
        else -> Sky.Rain
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "DynamicIslandAndroid/1.0")
            if (connection.responseCode != 200) throw IllegalStateException("Open-Meteo: ${connection.responseCode}")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
