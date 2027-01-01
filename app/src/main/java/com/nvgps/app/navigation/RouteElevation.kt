package com.nvgps.app.navigation

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.sqrt

/** Punto del perfil de elevación de una ruta. */
data class ElevationPoint(
    val distanceMeters: Double,
    val elevationMeters: Double,
)

/** Perfil de elevación de una ruta: puntos, alturas extremas y desniveles. */
data class RouteElevationProfile(
    val points: List<ElevationPoint>,
    val minElevationMeters: Double,
    val maxElevationMeters: Double,
    val totalDistanceMeters: Double,
    val gainMeters: Double,
    val lossMeters: Double,
)

private const val MAX_SAMPLE_POINTS = 100

/**
 * Muestrea la polilínea por distancia uniforme, incluyendo el inicio y el final.
 * Devuelve como máximo [maxPoints] puntos (el mínimo útil es 2).
 */
fun routeSamplePoints(geometry: List<LatLng>, maxPoints: Int = MAX_SAMPLE_POINTS): List<LatLng> {
    if (geometry.isEmpty()) return emptyList()
    if (geometry.size == 1 || maxPoints <= 1) return listOf(geometry.first())
    val cumulative = DoubleArray(geometry.size)
    for (index in 1 until geometry.size) {
        cumulative[index] = cumulative[index - 1] + haversineMeters(geometry[index - 1], geometry[index])
    }
    val total = cumulative.last()
    if (total <= 0.0 || !total.isFinite()) return listOf(geometry.first(), geometry.last())
    val count = maxPoints.coerceAtLeast(2)
    val result = ArrayList<LatLng>(count)
    var segment = 0
    for (step in 0 until count) {
        val target = total * step / (count - 1).toDouble()
        while (segment < geometry.size - 2 && cumulative[segment + 1] < target) segment += 1
        val segStart = cumulative[segment]
        val segEnd = cumulative[segment + 1]
        val fraction = if (segEnd > segStart) {
            ((target - segStart) / (segEnd - segStart)).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val a = geometry[segment]
        val b = geometry[segment + 1]
        result.add(
            LatLng(
                latitude = a.latitude + (b.latitude - a.latitude) * fraction,
                longitude = a.longitude + (b.longitude - a.longitude) * fraction,
            ),
        )
    }
    return result
}

/**
 * Arma el perfil de elevación con los puntos muestreados y sus alturas.
 * Ignora alturas NaN; devuelve null si hay menos de dos puntos válidos.
 */
fun buildElevationProfile(geometry: List<LatLng>, elevations: List<Double>): RouteElevationProfile? {
    if (geometry.size < 2 || elevations.isEmpty()) return null
    val count = minOf(geometry.size, elevations.size)
    val cumulative = DoubleArray(geometry.size)
    for (index in 1 until geometry.size) {
        cumulative[index] = cumulative[index - 1] + haversineMeters(geometry[index - 1], geometry[index])
    }
    val points = ArrayList<ElevationPoint>(count)
    var previous: ElevationPoint? = null
    var gain = 0.0
    var loss = 0.0
    var minElevation = Double.POSITIVE_INFINITY
    var maxElevation = Double.NEGATIVE_INFINITY
    for (index in 0 until count) {
        val elevation = elevations[index]
        if (!elevation.isFinite()) continue
        val point = ElevationPoint(cumulative[index], elevation)
        points.add(point)
        if (elevation < minElevation) minElevation = elevation
        if (elevation > maxElevation) maxElevation = elevation
        previous?.let { prev ->
            val delta = point.elevationMeters - prev.elevationMeters
            if (delta > 0.0) gain += delta else loss += -delta
        }
        previous = point
    }
    if (points.size < 2) return null
    return RouteElevationProfile(
        points = points,
        minElevationMeters = minElevation,
        maxElevationMeters = maxElevation,
        totalDistanceMeters = points.last().distanceMeters,
        gainMeters = gain,
        lossMeters = loss,
    )
}

/** Lee `{"elevation":[...]}` de la API pública de Open-Meteo. */
fun parseElevationResponse(body: String): List<Double>? {
    val trimmed = body.trim()
    if (!trimmed.startsWith("{")) return null
    return runCatching {
        val array = JSONObject(trimmed).optJSONArray("elevation") ?: return null
        if (array.length() == 0) return null
        val values = ArrayList<Double>(array.length())
        for (index in 0 until array.length()) {
            val value = array.optDouble(index, Double.NaN)
            values.add(value)
        }
        values
    }.getOrNull()
}

/**
 * Pide elevaciones de la ruta a la API pública de Open-Meteo (sin clave) y
 * devuelve el perfil en el hilo principal. Nunca lanza: si falla, devuelve null.
 */
object RouteElevationApi {
    private const val ELEVATION_URL = "https://api.open-meteo.com/v1/elevation"
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val QUERY_BUDGET_MS = 6_000L

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    fun fetch(route: RouteResult, onResult: (RouteElevationProfile?) -> Unit) {
        val geometry = route.geometry
        if (geometry.size < 2) {
            mainHandler.post { onResult(null) }
            return
        }
        executor.execute {
            val profile = runCatching { fetchSync(geometry) }.getOrNull()
            mainHandler.post { onResult(profile) }
        }
    }

    private fun fetchSync(geometry: List<LatLng>): RouteElevationProfile? {
        val samples = routeSamplePoints(geometry, MAX_SAMPLE_POINTS)
        if (samples.size < 2) return null
        val body = requestElevations(samples) ?: return null
        val elevations = parseElevationResponse(body) ?: return null
        return buildElevationProfile(samples, elevations)
    }

    private fun requestElevations(samples: List<LatLng>): String? {
        val latitudes = samples.joinToString(",") { "%.5f".format(java.util.Locale.US, it.latitude) }
        val longitudes = samples.joinToString(",") { "%.5f".format(java.util.Locale.US, it.longitude) }
        val url = "$ELEVATION_URL?latitude=$latitudes&longitude=$longitudes"
        val deadline = System.nanoTime() + QUERY_BUDGET_MS * 1_000_000L
        var lastError: Exception? = null
        for (attempt in 0..1) {
            val remainingMs = ((deadline - System.nanoTime()) / 1_000_000L).toInt()
            if (remainingMs < 300) break
            val connection = try {
                URL(url).openConnection() as HttpURLConnection
            } catch (error: Exception) {
                lastError = error
                break
            }
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = remainingMs.coerceAtMost(CONNECT_TIMEOUT_MS)
                connection.readTimeout = remainingMs.coerceAtMost(READ_TIMEOUT_MS)
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", USER_AGENT)
                connection.setRequestProperty("Accept", "application/json")
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IOException("Open-Meteo respondió HTTP $code")
                }
                return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (error: Exception) {
                lastError = error
            } finally {
                connection.disconnect()
            }
            if (attempt == 0) {
                runCatching { Thread.sleep(250) }
            }
        }
        android.util.Log.w("NvGpsElevation", "Sin perfil de elevación: ${lastError?.message}")
        return null
    }
}

/** Distancia mínima aproximada para pruebas de muestreo; evita warnings de import. */
@Suppress("unused")
private fun distanceForTest(a: LatLng, b: LatLng): Double = sqrt(
    Math.pow(a.latitude - b.latitude, 2.0) + Math.pow(a.longitude - b.longitude, 2.0),
)
