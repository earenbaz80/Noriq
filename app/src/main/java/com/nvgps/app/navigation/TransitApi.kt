package com.nvgps.app.navigation

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Rutas y horarios de transporte público con la API pública de Transitous (MOTIS).
 * No usa clave. Uso moderado; datos de los operadores locales y OpenStreetMap.
 */
object TransitApi {
    private const val TAG = "NvGpsTransit"
    private const val BASE_URL = "https://api.transitous.org"
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_ITINERARIES = 5
    private const val MAX_STOP_DEPARTURES = 24

    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Calcula itinerarios de transporte público entre dos coordenadas. */
    fun plan(
        fromLatitude: Double,
        fromLongitude: Double,
        toLatitude: Double,
        toLongitude: Double,
        onResult: (Result<List<TransitItinerary>>) -> Unit,
    ) {
        executor.execute {
            val result = runCatching {
                val query = "fromPlace=$fromLatitude,$fromLongitude" +
                    "&toPlace=$toLatitude,$toLongitude" +
                    "&numItineraries=$MAX_ITINERARIES"
                val body = request("$BASE_URL/api/v1/plan?$query")
                parseTransitPlan(body)
            }
            mainHandler.post { onResult(result) }
        }
    }

    /** Horarios y líneas que pasan por una parada. */
    fun stopInfo(
        stopId: String,
        onResult: (Result<TransitStopInfo>) -> Unit,
    ) {
        executor.execute {
            val result = runCatching {
                val encoded = URLEncoder.encode(stopId, "UTF-8")
                val body = request(
                    "$BASE_URL/api/v6/stoptimes?stopId=$encoded&n=$MAX_STOP_DEPARTURES",
                )
                parseTransitStopTimes(body, "Parada", Double.NaN, Double.NaN)
            }
            mainHandler.post { onResult(result) }
        }
    }

    private fun request(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Language", "es")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = connection.errorStream
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                Log.w(TAG, "Transitous respondió $code: ${errorBody.take(300)}")
                val message = when (code) {
                    429 -> "El servicio de transporte está ocupado. Espera un momento."
                    400, 404 -> "No se encontró una ruta de transporte para ese destino."
                    else -> "No se pudo calcular la ruta en transporte público. Inténtalo de nuevo."
                }
                throw IOException(message)
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

/** Calcula el tiempo estimado de cada modo para mostrar la fila de modos. */
internal class ModeEstimateRequest(
    private val fromLatitude: Double,
    private val fromLongitude: Double,
    private val target: PlaceResult,
    private val onUpdate: (Map<String, ModeEstimate>) -> Unit,
) {
    private val estimates = LinkedHashMap<String, ModeEstimate>()
    @Volatile
    private var cancelled = false

    private val valhallaProfiles = listOf(
        VehicleProfile.CAR,
        VehicleProfile.MOTORCYCLE,
        VehicleProfile.BICYCLE,
        VehicleProfile.PEDESTRIAN,
        VehicleProfile.HIKING,
    )

    fun cancel() {
        cancelled = true
    }

    fun start() {
        for (profile in valhallaProfiles) {
            estimates[profile.key] = ModeEstimate(loading = true)
        }
        estimates[VehicleProfile.TRANSIT.key] = ModeEstimate(loading = true)
        publish()
        fetchTransit()
        fetchNextProfile(0)
    }

    private fun publish() {
        if (!cancelled) onUpdate(estimates.toMap())
    }

    private fun update(key: String, estimate: ModeEstimate) {
        if (cancelled) return
        estimates[key] = estimate
        publish()
    }

    private fun fetchNextProfile(index: Int) {
        if (cancelled) return
        val profile = valhallaProfiles.getOrNull(index) ?: return
        NavigationApi.route(
            fromLatitude = fromLatitude,
            fromLongitude = fromLongitude,
            toLatitude = target.latitude,
            toLongitude = target.longitude,
            options = RouteOptions(profile = profile, alternates = 0),
            onResult = { result ->
                result.onSuccess { response ->
                    update(
                        profile.key,
                        ModeEstimate(durationSeconds = response.route.durationSeconds.toInt()),
                    )
                }.onFailure { error ->
                    Log.w("NvGpsTransit", "Sin estimación para ${profile.key}: ${error.message}")
                    update(profile.key, ModeEstimate(failed = true))
                }
                fetchNextProfile(index + 1)
            },
        )
    }

    private fun fetchTransit() {
        TransitApi.plan(
            fromLatitude = fromLatitude,
            fromLongitude = fromLongitude,
            toLatitude = target.latitude,
            toLongitude = target.longitude,
        ) { result ->
            result.onSuccess { raw ->
                val best = selectTransitItineraries(raw).firstOrNull()
                if (best == null) {
                    update(VehicleProfile.TRANSIT.key, ModeEstimate(failed = true))
                } else {
                    update(
                        VehicleProfile.TRANSIT.key,
                        ModeEstimate(
                            durationSeconds = best.durationSeconds,
                            connections = best.connections,
                        ),
                    )
                }
            }.onFailure { error ->
                Log.w("NvGpsTransit", "Sin estimación de transporte: ${error.message}")
                update(VehicleProfile.TRANSIT.key, ModeEstimate(failed = true))
            }
        }
    }
}
