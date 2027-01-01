package com.nvgps.app.navigation

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.floor

/** Capa de datos OSM: límites de velocidad (liviana) o carriles/radares (pesada). */
enum class OsmDataLayer {
    LIMITS,
    DETAILS,
}

/** Estado de los límites OSM que se muestra en la interfaz. */
enum class OsmLimitsState {
    LOADING,
    AVAILABLE,
    UNAVAILABLE,
}

internal data class OsmLayerResult(
    val response: OsmRoadResponse,
    val success: Boolean,
)

internal data class ZoneCell(
    val latIndex: Int,
    val lonIndex: Int,
)

/**
 * Carga datos OSM por celdas (zonas) y los guarda en una caché en memoria.
 * El mapa y la ruta piden las mismas celdas: la caché y las consultas en curso
 * compartidas evitan repetir la consulta a Overpass.
 */
object OsmRoadRepository {
    private const val TAG = "NvGpsOsm"
    private const val ZONE_SPAN_DEGREES = 0.05
    private const val ZONE_BBOX_PADDING_DEGREES = 0.0015
    private const val ZONE_CACHE_TTL_MS = 30 * 60 * 1000L
    private const val ZONE_CACHE_MAX_ENTRIES = 80
    private const val LIMITS_BUDGET_MS = 5_000L
    private const val LIMITS_READ_TIMEOUT_MS = 4_500
    private const val DETAILS_BUDGET_MS = 8_000L
    private const val DETAILS_READ_TIMEOUT_MS = 7_000
    private const val IN_FLIGHT_WAIT_SECONDS = 15L

    /** Se puede reemplazar en tests para no usar la red. */
    internal var queryRunner: (query: String, budgetMs: Long, readTimeoutMs: Int) -> String =
        { query, budgetMs, readTimeoutMs ->
            OsmOverpass.query(query, budgetMs, readTimeoutMs)
        }

    /** Se puede reemplazar en tests para no depender de org.json de Android. */
    internal var responseParser: (String) -> OsmRoadResponse = { body ->
        OsmRoadData.parseResponse(body)
    }

    private data class ZoneKey(val cell: ZoneCell, val layer: OsmDataLayer)

    private data class CachedZone(
        val response: OsmRoadResponse,
        val fetchedAtMs: Long,
    )

    private class InFlight {
        val latch = CountDownLatch(1)

        @Volatile
        var success = false
    }

    private val lock = Any()
    private val cache = object : LinkedHashMap<ZoneKey, CachedZone>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ZoneKey, CachedZone>?): Boolean =
            size > ZONE_CACHE_MAX_ENTRIES
    }
    private val inFlight = HashMap<ZoneKey, InFlight>()

    internal fun loadRouteLimits(route: RouteResult): OsmLayerResult = loadRoute(route, OsmDataLayer.LIMITS)

    internal fun loadRouteDetails(route: RouteResult): OsmLayerResult = loadRoute(route, OsmDataLayer.DETAILS)

    /**
     * Carga los datos OSM del mapa y del modo crucero usando las mismas celdas
     * que la ruta. Devuelve null si no hay datos en línea.
     */
    fun loadMapAround(latitude: Double, longitude: Double, latDelta: Double): OsmRoadResponse? {
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.2)
        val lonDelta = (latDelta / cosLat).coerceAtMost(0.2)
        val south = (latitude - latDelta).coerceAtLeast(-90.0)
        val north = (latitude + latDelta).coerceAtMost(90.0)
        val west = (longitude - lonDelta).coerceAtLeast(-180.0)
        val east = (longitude + lonDelta).coerceAtMost(180.0)
        val cells = cellsForBounds(south, west, north, east)
        val limits = loadCells(cells, OsmDataLayer.LIMITS)
        val details = loadCells(cells, OsmDataLayer.DETAILS)
        val responses = listOfNotNull(
            limits.response.takeIf { it.hasMapData() },
            details.response.takeIf { it.hasMapData() },
        )
        if (responses.isEmpty()) return null
        val merged = responses.reduce { current, next -> OsmRoadData.mergeResponses(next, current) }
        val clipped = filterResponseToBounds(
            merged,
            OsmRoadData.BBox(south = south, west = west, north = north, east = east),
        )
        return clipped.takeIf { it.hasMapData() }
    }

    internal fun cellsForGeometry(geometry: List<LatLng>): List<ZoneCell> =
        geometry.map { point -> cellFor(point.latitude, point.longitude) }.distinct()

    internal fun cellsForBounds(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): List<ZoneCell> {
        val minLat = floor(south / ZONE_SPAN_DEGREES).toInt()
        val maxLat = floor(north / ZONE_SPAN_DEGREES).toInt()
        val minLon = floor(west / ZONE_SPAN_DEGREES).toInt()
        val maxLon = floor(east / ZONE_SPAN_DEGREES).toInt()
        val cells = ArrayList<ZoneCell>()
        for (lat in minLat..maxLat) {
            for (lon in minLon..maxLon) {
                cells.add(ZoneCell(lat, lon))
            }
        }
        return cells
    }

    private fun cellFor(latitude: Double, longitude: Double): ZoneCell = ZoneCell(
        latIndex = floor(latitude / ZONE_SPAN_DEGREES).toInt(),
        lonIndex = floor(longitude / ZONE_SPAN_DEGREES).toInt(),
    )

    private fun cellBounds(cell: ZoneCell): OsmRoadData.BBox = OsmRoadData.BBox(
        south = (cell.latIndex * ZONE_SPAN_DEGREES - ZONE_BBOX_PADDING_DEGREES).coerceAtLeast(-90.0),
        west = (cell.lonIndex * ZONE_SPAN_DEGREES - ZONE_BBOX_PADDING_DEGREES).coerceAtLeast(-180.0),
        north = ((cell.latIndex + 1) * ZONE_SPAN_DEGREES + ZONE_BBOX_PADDING_DEGREES).coerceAtMost(90.0),
        east = ((cell.lonIndex + 1) * ZONE_SPAN_DEGREES + ZONE_BBOX_PADDING_DEGREES).coerceAtMost(180.0),
    )

    private fun loadRoute(route: RouteResult, layer: OsmDataLayer): OsmLayerResult {
        val cells = cellsForGeometry(route.geometry)
        if (cells.isEmpty()) return OsmLayerResult(OsmRoadResponse(), success = false)
        return loadCells(cells, layer)
    }

    private fun loadCells(cells: List<ZoneCell>, layer: OsmDataLayer): OsmLayerResult {
        val uniqueCells = cells.distinct()
        if (uniqueCells.isEmpty()) return OsmLayerResult(OsmRoadResponse(), success = false)

        val responses = ArrayList<OsmRoadResponse>()
        val waiting = ArrayList<Pair<ZoneKey, InFlight>>()
        val ownFlights = ArrayList<Pair<ZoneKey, InFlight>>()
        val ownCells = ArrayList<ZoneCell>()
        var success = true
        val now = System.currentTimeMillis()

        synchronized(lock) {
            for (cell in uniqueCells) {
                val key = ZoneKey(cell, layer)
                val cached = cache[key]
                if (cached != null && now - cached.fetchedAtMs <= ZONE_CACHE_TTL_MS) {
                    responses.add(cached.response)
                    continue
                }
                if (cached != null) cache.remove(key)
                val current = inFlight[key]
                if (current != null) {
                    waiting.add(key to current)
                } else {
                    val flight = InFlight()
                    inFlight[key] = flight
                    ownCells.add(cell)
                    ownFlights.add(key to flight)
                }
            }
        }

        for ((_, flight) in waiting) {
            try {
                flight.latch.await(IN_FLIGHT_WAIT_SECONDS, TimeUnit.SECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                success = false
            }
        }
        for ((key, flight) in waiting) {
            if (!flight.success) {
                success = false
                continue
            }
            synchronized(lock) {
                cache[key]?.let { entry -> responses.add(entry.response) }
            }
        }

        if (ownCells.isNotEmpty()) {
            var ownSuccess = false
            try {
                val boxes = ownCells.map(::cellBounds)
                val query = OsmRoadData.buildLayerQuery(boxes, layer)
                val body = when (layer) {
                    OsmDataLayer.LIMITS -> queryRunner(query, LIMITS_BUDGET_MS, LIMITS_READ_TIMEOUT_MS)
                    OsmDataLayer.DETAILS -> queryRunner(query, DETAILS_BUDGET_MS, DETAILS_READ_TIMEOUT_MS)
                }
                val response = responseParser(body)
                val queriedAt = System.currentTimeMillis()
                synchronized(lock) {
                    for (cell in ownCells) {
                        val key = ZoneKey(cell, layer)
                        val cellResponse = filterResponseToBounds(response, cellBounds(cell))
                        cache[key] = CachedZone(cellResponse, queriedAt)
                    }
                    completeFlights(ownFlights, success = true)
                }
                responses.add(response)
                ownSuccess = true
            } catch (error: Exception) {
                runCatching {
                    android.util.Log.w(
                        TAG,
                        "Sin datos OSM (${layer.name.lowercase()}): ${error.message}",
                    )
                }
                synchronized(lock) {
                    completeFlights(ownFlights, success = false)
                }
            }
            if (!ownSuccess) success = false
        }

        var merged = OsmRoadResponse()
        for (response in responses) {
            merged = if (merged.hasMapData()) OsmRoadData.mergeResponses(response, merged) else response
        }
        return OsmLayerResult(merged, success)
    }

    private fun completeFlights(
        flights: List<Pair<ZoneKey, InFlight>>,
        success: Boolean,
    ) {
        for ((key, flight) in flights) {
            flight.success = success
            flight.latch.countDown()
            inFlight.remove(key)
        }
    }

    private fun filterResponseToBounds(
        response: OsmRoadResponse,
        bounds: OsmRoadData.BBox,
    ): OsmRoadResponse {
        fun inside(latitude: Double, longitude: Double): Boolean =
            latitude in bounds.south..bounds.north && longitude in bounds.west..bounds.east
        fun pathIntersects(path: List<LatLng>): Boolean {
            if (path.isEmpty()) return false
            var south = Double.MAX_VALUE
            var north = -Double.MAX_VALUE
            var west = Double.MAX_VALUE
            var east = -Double.MAX_VALUE
            for (point in path) {
                south = minOf(south, point.latitude)
                north = maxOf(north, point.latitude)
                west = minOf(west, point.longitude)
                east = maxOf(east, point.longitude)
            }
            return south <= bounds.north && north >= bounds.south &&
                west <= bounds.east && east >= bounds.west
        }
        return OsmRoadResponse(
            ways = response.ways.filter { way -> pathIntersects(way.nodes) },
            cameras = response.cameras.filter { camera -> inside(camera.latitude, camera.longitude) },
            junctions = response.junctions.filter { junction -> inside(junction.latitude, junction.longitude) },
            signals = response.signals.filter { signal -> inside(signal.latitude, signal.longitude) },
            averageSpeedZones = response.averageSpeedZones.filter { zone -> pathIntersects(zone.path) },
            crossings = response.crossings.filter { crossing ->
                inside(crossing.latitude, crossing.longitude)
            },
            trafficSigns = response.trafficSigns.filter { sign ->
                inside(sign.latitude, sign.longitude)
            },
        )
    }

    internal fun clearCache() {
        synchronized(lock) {
            cache.clear()
            inFlight.clear()
        }
    }
}
