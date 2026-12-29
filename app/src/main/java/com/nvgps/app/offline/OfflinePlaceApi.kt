package com.nvgps.app.offline

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Resultado de búsqueda de un lugar descargable (país, región o ciudad). */
data class OfflinePlaceResult(
    val name: String,
    val displayName: String,
    val osmType: String,
    val osmId: Long,
    val latitude: Double,
    val longitude: Double,
)

/**
 * Busca países, regiones y ciudades en Nominatim y obtiene su contorno para
 * planificar la descarga sin conexión. Uso moderado, igual que la búsqueda de
 * destinos de la app.
 */
object OfflinePlaceApi {
    private const val NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search"
    private const val NOMINATIM_LOOKUP_URL = "https://nominatim.openstreetmap.org/lookup"
    private const val USER_AGENT = "Noriq/0.7 (Android navigation app)"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val POLYGON_THRESHOLD = "0.002"
    private val REGION_TYPES = setOf("state", "province", "region", "county")
    private val CITY_TYPES = setOf("city", "town", "village", "municipality", "hamlet")

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun search(
        query: String,
        kind: OfflineAreaKind,
        onResult: (Result<List<OfflinePlaceResult>>) -> Unit,
    ) {
        val featureType = when (kind) {
            OfflineAreaKind.COUNTRY -> "country"
            OfflineAreaKind.REGION -> "state"
            else -> "city"
        }
        executor.execute {
            val result = runCatching { searchPlaces(query, featureType) }
            mainHandler.post { onResult(result) }
        }
    }

    fun fetchArea(
        place: OfflinePlaceResult,
        kind: OfflineAreaKind,
        onResult: (Result<OfflineArea>) -> Unit,
    ) {
        executor.execute {
            val result = runCatching { fetchPlaceArea(place, kind) }
            mainHandler.post { onResult(result) }
        }
    }

    private fun searchPlaces(query: String, featureType: String): List<OfflinePlaceResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL(
            "$NOMINATIM_SEARCH_URL?format=jsonv2&q=$encoded&limit=8&addressdetails=1" +
                "&featuretype=$featureType&accept-language=es",
        )
        val connection = openConnection(url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException(
                    if (code == 429) {
                        "El buscador está ocupado. Espera un momento."
                    } else {
                        "No se pudo buscar. Comprueba tu conexión."
                    },
                )
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val array = JSONArray(body)
            val places = ArrayList<OfflinePlaceResult>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val osmType = item.optString("osm_type").lowercase()
                val osmId = item.optLong("osm_id", 0L)
                val latitude = item.optString("lat").toDoubleOrNull() ?: continue
                val longitude = item.optString("lon").toDoubleOrNull() ?: continue
                val displayName = item.optString("display_name").trim()
                val name = item.optString("name").trim().ifEmpty {
                    displayName.substringBefore(",").trim()
                }
                if (osmId <= 0L || osmType.isBlank()) continue
                if (name.isEmpty() || displayName.isEmpty()) continue
                if (!latitude.isFinite() || !longitude.isFinite()) continue
                val addressType = item.optString("addresstype").lowercase()
                val allowed = when (featureType) {
                    "country" -> addressType == "country"
                    "state" -> addressType in REGION_TYPES
                    else -> addressType in CITY_TYPES
                }
                if (!allowed) continue
                places.add(
                    OfflinePlaceResult(
                        name = name,
                        displayName = displayName,
                        osmType = osmType,
                        osmId = osmId,
                        latitude = latitude,
                        longitude = longitude,
                    ),
                )
            }
            return places
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchPlaceArea(
        place: OfflinePlaceResult,
        kind: OfflineAreaKind,
    ): OfflineArea {
        val prefix = when (place.osmType) {
            "relation" -> "R"
            "way" -> "W"
            else -> "N"
        }
        val url = URL(
            "$NOMINATIM_LOOKUP_URL?osm_ids=$prefix${place.osmId}&format=jsonv2" +
                "&polygon_geojson=1&polygon_threshold=$POLYGON_THRESHOLD&accept-language=es",
        )
        val connection = openConnection(url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException(
                    if (code == 429) {
                        "El buscador está ocupado. Espera un momento."
                    } else {
                        "No se pudo obtener el contorno de la zona. Comprueba tu conexión."
                    },
                )
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val array = JSONArray(body)
            val item = array.optJSONObject(0)
                ?: throw IOException("No se pudo obtener el contorno de la zona. Inténtalo de nuevo.")
            val rings = parsePolygonRings(item.optJSONObject("geojson"))
            val resolvedName = item.optString("name").trim().ifEmpty { place.name }
            if (rings.isEmpty()) {
                // Sin contorno (por ejemplo, una ciudad sin límite administrativo):
                // se descarga un círculo alrededor del centro del lugar.
                val radiusKm = when (kind) {
                    OfflineAreaKind.CITY -> 6.0
                    OfflineAreaKind.REGION -> 20.0
                    OfflineAreaKind.COUNTRY -> 50.0
                    OfflineAreaKind.CIRCLE -> 5.0
                }
                return OfflineArea(
                    kind = kind,
                    name = resolvedName,
                    centerLat = place.latitude,
                    centerLon = place.longitude,
                    radiusKm = radiusKm,
                )
            }
            var south = Double.MAX_VALUE
            var north = -Double.MAX_VALUE
            var west = Double.MAX_VALUE
            var east = -Double.MAX_VALUE
            for (ring in rings) {
                for (point in ring) {
                    south = min(south, point.latitude)
                    north = max(north, point.latitude)
                    west = min(west, point.longitude)
                    east = max(east, point.longitude)
                }
            }
            if (!south.isFinite() || !north.isFinite() || north <= south ||
                !west.isFinite() || !east.isFinite()
            ) {
                throw IOException("No se pudo obtener el contorno de la zona. Inténtalo de nuevo.")
            }
            val bounds = OfflineBounds(south = south, west = west, north = north, east = east)
            // El centro guardado queda dentro del contorno, no en el centro del recuadro.
            val center = interiorPointFor(rings, bounds)
            val centerLat = center.latitude
            val centerLon = center.longitude
            var radiusKm = 0.0
            for (ring in rings) {
                for (point in ring) {
                    radiusKm = max(
                        radiusKm,
                        haversineKm(centerLat, centerLon, point.latitude, point.longitude),
                    )
                }
            }
            return OfflineArea(
                kind = kind,
                name = resolvedName,
                centerLat = centerLat,
                centerLon = centerLon,
                radiusKm = radiusKm.coerceAtLeast(1.0),
                bounds = bounds,
                rings = rings,
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun parsePolygonRings(geojson: JSONObject?): List<List<OfflineCoord>> {
        if (geojson == null) return emptyList()
        val rings = ArrayList<List<OfflineCoord>>()
        when (geojson.optString("type")) {
            "Polygon" -> {
                val coordinates = geojson.optJSONArray("coordinates") ?: return emptyList()
                parseRing(coordinates.optJSONArray(0))?.let { rings.add(it) }
            }
            "MultiPolygon" -> {
                val polygons = geojson.optJSONArray("coordinates") ?: return emptyList()
                for (index in 0 until polygons.length()) {
                    val polygon = polygons.optJSONArray(index) ?: continue
                    parseRing(polygon.optJSONArray(0))?.let { rings.add(it) }
                }
            }
        }
        return rings
    }

    private fun parseRing(array: JSONArray?): List<OfflineCoord>? {
        if (array == null) return null
        val ring = ArrayList<OfflineCoord>(array.length())
        for (index in 0 until array.length()) {
            val pair = array.optJSONArray(index) ?: continue
            val longitude = pair.optDouble(0, Double.NaN)
            val latitude = pair.optDouble(1, Double.NaN)
            if (longitude.isFinite() && latitude.isFinite()) {
                ring.add(OfflineCoord(longitude, latitude))
            }
        }
        return if (ring.size >= 3) ring else null
    }

    private fun openConnection(url: URL): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val deltaLat = Math.toRadians(lat2 - lat1)
        val deltaLon = Math.toRadians(lon2 - lon1)
        val a = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2 * 6371.0088 * asin(min(1.0, sqrt(a)))
    }
}
