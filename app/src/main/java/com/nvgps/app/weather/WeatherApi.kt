package com.nvgps.app.weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class WeatherDay(
    val date: String,
    val weatherCode: Int,
    val maxC: Double,
    val minC: Double,
)

data class WeatherReport(
    val temperatureC: Double,
    val apparentC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val precipitationMm: Double,
    val weatherCode: Int,
    val days: List<WeatherDay>,
)

/**
 * Clima actual y previsión corta con Open-Meteo (https://open-meteo.com), API pública
 * sin clave. Los datos son CC BY 4.0 y se muestran con atribución en el panel.
 */
object WeatherApi {
    private const val ENDPOINT = "https://api.open-meteo.com/v1/forecast"
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"

    suspend fun load(latitude: Double, longitude: Double): WeatherReport? =
        withContext(Dispatchers.IO) {
            try {
                fetch(latitude, longitude)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
        }

    private fun fetch(latitude: Double, longitude: Double): WeatherReport {
        val lat = String.format(Locale.US, "%.5f", latitude)
        val lon = String.format(Locale.US, "%.5f", longitude)
        val query = "latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature," +
            "precipitation,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=4"
        val connection = URL("$ENDPOINT?$query").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Weather HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val temperature = current.getDouble("temperature_2m")
            val daily = json.optJSONObject("daily")
            val days = mutableListOf<WeatherDay>()
            if (daily != null) {
                val times = daily.optJSONArray("time")
                val codes = daily.optJSONArray("weather_code")
                val maxes = daily.optJSONArray("temperature_2m_max")
                val mins = daily.optJSONArray("temperature_2m_min")
                if (times != null && codes != null && maxes != null && mins != null) {
                    val count = minOf(times.length(), codes.length(), maxes.length(), mins.length())
                    for (index in 0 until count) {
                        val maxC = maxes.optDouble(index)
                        val minC = mins.optDouble(index)
                        if (!maxC.isFinite() || !minC.isFinite()) continue
                        days.add(
                            WeatherDay(
                                date = times.optString(index),
                                weatherCode = codes.optInt(index),
                                maxC = maxC,
                                minC = minC,
                            ),
                        )
                    }
                }
            }
            return WeatherReport(
                temperatureC = temperature,
                apparentC = current.optDouble("apparent_temperature", temperature),
                humidityPercent = current.optInt("relative_humidity_2m"),
                windKmh = current.optDouble("wind_speed_10m", 0.0),
                precipitationMm = current.optDouble("precipitation", 0.0),
                weatherCode = current.getInt("weather_code"),
                days = days,
            )
        } finally {
            connection.disconnect()
        }
    }
}
