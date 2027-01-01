package com.nvgps.app.navigation

import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.cos
import kotlin.math.hypot

/** Lugar de interés de OpenStreetMap situado cerca del corredor de una ruta. */
data class RoutePlace(
    val id: Long,
    val name: String,
    /** Clave de categoría de POI: food, fuel, parking, lodging, health, shopping, transit o leisure. */
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val routeProgressMeters: Double,
    val distanceFromRouteMeters: Double,
)

private const val PLACES_BBOX_MARGIN_DEGREES = 0.02
private const val PLACES_MAX_DISTANCE_METERS = 400.0
private const val PLACES_MAX_RESULTS = 30
private const val PLACES_QUERY_BUDGET_MS = 5_000L
private const val PLACES_QUERY_READ_TIMEOUT_MS = 4_500
private const val PLACES_MAX_PARSED = 150

/** Regla de etiquetas OSM: sirve para la consulta Overpass y para clasificar el resultado. */
private class PlaceTagRule(
    val key: String,
    val values: List<String> = emptyList(),
    val wildcard: Boolean = false,
) {
    fun overpassClause(bbox: String): String = when {
        wildcard -> "nwr[\"$key\"]($bbox)"
        values.size == 1 -> "nwr[\"$key\"=\"${values.first()}\"]($bbox)"
        else -> {
            val options = values.joinToString("|")
            "nwr[\"$key\"~\"^($options)$\"]($bbox)"
        }
    }

    fun matches(tags: JSONObject): Boolean =
        if (wildcard) tags.optString(key).isNotBlank() else tags.optString(key) in values
}

private class PlaceCategorySpec(
    val key: String,
    val rules: List<PlaceTagRule>,
)

/** Categorías en el orden en que se consultan y clasifican los lugares. */
private val PLACE_CATEGORIES: List<PlaceCategorySpec> = listOf(
    PlaceCategorySpec(
        "food",
        listOf(
            PlaceTagRule(
                "amenity",
                listOf("restaurant", "cafe", "fast_food", "bar", "pub", "food_court", "ice_cream"),
            ),
        ),
    ),
    PlaceCategorySpec("fuel", listOf(PlaceTagRule("amenity", listOf("fuel")))),
    PlaceCategorySpec("parking", listOf(PlaceTagRule("amenity", listOf("parking")))),
    PlaceCategorySpec(
        "lodging",
        listOf(
            PlaceTagRule(
                "tourism",
                listOf("hotel", "hostel", "guest_house", "motel", "apartment", "camp_site"),
            ),
        ),
    ),
    PlaceCategorySpec(
        "health",
        listOf(
            PlaceTagRule(
                "amenity",
                listOf("pharmacy", "hospital", "clinic", "doctors", "dentist"),
            ),
        ),
    ),
    PlaceCategorySpec("shopping", listOf(PlaceTagRule("shop", wildcard = true))),
    PlaceCategorySpec(
        "transit",
        listOf(
            PlaceTagRule("highway", listOf("bus_stop")),
            PlaceTagRule("railway", listOf("station", "tram_stop", "halt")),
            PlaceTagRule("amenity", listOf("bus_station")),
        ),
    ),
    PlaceCategorySpec(
        "leisure",
        listOf(
            PlaceTagRule(
                "tourism",
                listOf("attraction", "museum", "viewpoint", "zoo", "theme_park"),
            ),
            PlaceTagRule(
                "leisure",
                listOf("park", "garden", "sports_centre", "fitness_centre", "playground", "stadium"),
            ),
        ),
    ),
)

/**
 * Construye la consulta Overpass de lugares de interés dentro del rectángulo que
 * rodea la ruta (con un margen de ~0,02°). Devuelve null si no hay categorías o ruta.
 */
fun placesOverpassQuery(route: RouteResult, categories: Set<String>): String? {
    val geometry = route.geometry
    if (geometry.size < 2 || categories.isEmpty()) return null
    val south = geometry.minOf { it.latitude } - PLACES_BBOX_MARGIN_DEGREES
    val north = geometry.maxOf { it.latitude } + PLACES_BBOX_MARGIN_DEGREES
    val west = geometry.minOf { it.longitude } - PLACES_BBOX_MARGIN_DEGREES
    val east = geometry.maxOf { it.longitude } + PLACES_BBOX_MARGIN_DEGREES
    val bbox = String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", south, west, north, east)
    val clauses = PLACE_CATEGORIES
        .filter { it.key in categories }
        .flatMap { category -> category.rules.map { rule -> "  ${rule.overpassClause(bbox)};" } }
    if (clauses.isEmpty()) return null
    return "[out:json][timeout:20];\n(\n" +
        clauses.joinToString("\n") + "\n" +
        ");\nout tags center $PLACES_MAX_PARSED;\n"
}

private fun classifyPlace(tags: JSONObject, categories: Set<String>): String? =
    PLACE_CATEGORIES
        .firstOrNull { category ->
            category.key in categories && category.rules.any { rule -> rule.matches(tags) }
        }
        ?.key

/** Lee los elementos de Overpass (nodos, vías y relaciones con `center`). */
fun parsePlaces(body: String, categories: Set<String>): List<RoutePlace> {
    if (categories.isEmpty()) return emptyList()
    val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
    val elements = root.optJSONArray("elements") ?: return emptyList()
    val result = ArrayList<RoutePlace>()
    val seen = HashSet<Long>()
    for (index in 0 until elements.length()) {
        val element = elements.optJSONObject(index) ?: continue
        val id = element.optLong("id", 0L)
        if (id <= 0L || !seen.add(id)) continue
        val tags = element.optJSONObject("tags") ?: continue
        val name = tags.optString("name").trim()
        if (name.isEmpty()) continue
        val category = classifyPlace(tags, categories) ?: continue
        val center = element.optJSONObject("center")
        val geometry = element.optJSONArray("geometry")
        var latitude = center?.optDouble("lat", Double.NaN)?.takeIf { it.isFinite() }
            ?: element.optDouble("lat", Double.NaN).takeIf { it.isFinite() }
        var longitude = center?.optDouble("lon", Double.NaN)?.takeIf { it.isFinite() }
            ?: element.optDouble("lon", Double.NaN).takeIf { it.isFinite() }
        if ((latitude == null || longitude == null) && geometry != null && geometry.length() > 0) {
            val first = geometry.optJSONObject(0)
            if (first != null) {
                latitude = first.optDouble("lat", Double.NaN).takeIf { it.isFinite() }
                longitude = first.optDouble("lon", Double.NaN).takeIf { it.isFinite() }
            }
        }
        if (latitude == null || longitude == null) continue
        result.add(
            RoutePlace(
                id = id,
                name = name,
                category = category,
                latitude = latitude,
                longitude = longitude,
                routeProgressMeters = 0.0,
                distanceFromRouteMeters = 0.0,
            ),
        )
        if (result.size >= PLACES_MAX_PARSED) break
    }
    return result
}

/** Índice del corredor de la ruta (requiere al menos dos puntos). */
private class CorridorIndex(private val geometry: List<LatLng>) {
    private val cumulative = DoubleArray(geometry.size)
    private val cosLat = cos(Math.toRadians(geometry[geometry.size / 2].latitude))

    data class Nearest(val progressMeters: Double, val distanceMeters: Double)

    init {
        for (index in 1 until geometry.size) {
            cumulative[index] = cumulative[index - 1] + haversineMeters(geometry[index - 1], geometry[index])
        }
    }

    fun nearest(latitude: Double, longitude: Double): Nearest {
        val px = longitude * 111_320.0 * cosLat
        val py = latitude * 110_540.0
        var bestDistance = Double.MAX_VALUE
        var bestProgress = 0.0
        for (index in 0 until geometry.size - 1) {
            val ax = geometry[index].longitude * 111_320.0 * cosLat
            val ay = geometry[index].latitude * 110_540.0
            val bx = geometry[index + 1].longitude * 111_320.0 * cosLat
            val by = geometry[index + 1].latitude * 110_540.0
            val vx = bx - ax
            val vy = by - ay
            val lengthSquared = vx * vx + vy * vy
            val segmentLength = cumulative[index + 1] - cumulative[index]
            val t = if (lengthSquared <= 1e-9) {
                0.0
            } else {
                (((px - ax) * vx + (py - ay) * vy) / lengthSquared).coerceIn(0.0, 1.0)
            }
            val distance = hypot(px - (ax + vx * t), py - (ay + vy * t))
            if (distance < bestDistance) {
                bestDistance = distance
                bestProgress = cumulative[index] + segmentLength * t
            }
        }
        return Nearest(bestProgress, bestDistance)
    }
}

/**
 * Calcula distancia al corredor y progreso en la ruta, descarta los lugares que
 * superan [maxDistanceMeters], ordena por avance y limita a [maxPlaces].
 */
fun matchPlacesToRoute(
    places: List<RoutePlace>,
    route: RouteResult,
    maxDistanceMeters: Double = PLACES_MAX_DISTANCE_METERS,
    maxPlaces: Int = PLACES_MAX_RESULTS,
): List<RoutePlace> {
    if (places.isEmpty() || route.geometry.size < 2 || maxPlaces <= 0) return emptyList()
    val index = CorridorIndex(route.geometry)
    val matched = ArrayList<RoutePlace>()
    for (place in places) {
        val nearest = index.nearest(place.latitude, place.longitude)
        if (nearest.distanceMeters > maxDistanceMeters) continue
        matched.add(
            place.copy(
                routeProgressMeters = nearest.progressMeters,
                distanceFromRouteMeters = nearest.distanceMeters,
            ),
        )
    }
    return matched.sortedBy { it.routeProgressMeters }.take(maxPlaces)
}

/**
 * Busca lugares de las categorías indicadas cerca del corredor de la ruta usando
 * Overpass (OpenStreetMap, ODbL). Devuelve una lista vacía si falla.
 */
object OsmPlacesAlongRoute {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    fun fetch(
        route: RouteResult,
        categories: Set<String>,
        onResult: (List<RoutePlace>) -> Unit,
    ) {
        val query = placesOverpassQuery(route, categories)
        if (query == null) {
            mainHandler.post { onResult(emptyList()) }
            return
        }
        executor.execute {
            val places = runCatching {
                val body = OsmOverpass.query(query, PLACES_QUERY_BUDGET_MS, PLACES_QUERY_READ_TIMEOUT_MS)
                val parsed = parsePlaces(body, categories)
                matchPlacesToRoute(parsed, route)
            }.getOrElse {
                Log.w("NvGpsPlaces", "Sin lugares en la ruta: ${it.message}")
                emptyList()
            }
            mainHandler.post { onResult(places) }
        }
    }
}
