package com.nvgps.app.navigation

import org.json.JSONObject
import java.io.IOException
import kotlin.math.cos
import kotlin.math.floor

/** Aviso de tráfico tomado de OpenStreetMap: obra o corte en la vía. */
data class OsmRoadEvent(
    val id: Long,
    val kind: String,
    val latitude: Double,
    val longitude: Double,
    val name: String?,
    val openingDate: String?,
    val note: String?,
)

/**
 * Carga obras y cortes de OpenStreetMap usando Overpass API (ODbL).
 * Consulta por celdas de 0,05° y guarda el resultado 15 minutos en memoria.
 * No usa claves ni cuentas.
 */
object OsmRoadEvents {
    private const val CELL_SPAN_DEGREES = 0.05
    private const val CELL_PADDING_DEGREES = 0.002
    private const val CACHE_TTL_MS = 15 * 60 * 1000L
    private const val CACHE_MAX_ENTRIES = 48
    private const val QUERY_BUDGET_MS = 5_000L
    private const val QUERY_READ_TIMEOUT_MS = 4_500
    private const val MAX_EVENTS = 150

    private const val HIGHWAY_REGEX =
        "^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|" +
            "service|pedestrian|road|motorway_link|trunk_link|primary_link|secondary_link|" +
            "tertiary_link|track|path|footway|cycleway|steps)$"

    private val CONSTRUCTION_TYPES = setOf(
        "minor",
        "motorway",
        "trunk",
        "primary",
        "secondary",
        "tertiary",
        "unclassified",
        "residential",
        "living_street",
        "service",
        "pedestrian",
        "road",
        "motorway_link",
        "trunk_link",
        "primary_link",
        "secondary_link",
        "tertiary_link",
        "track",
        "path",
        "footway",
        "cycleway",
        "steps",
        "yes",
    )

    /** Se puede reemplazar en tests para no usar la red. */
    internal var queryRunner: (query: String, budgetMs: Long, readTimeoutMs: Int) -> String =
        { query, budgetMs, readTimeoutMs ->
            OsmOverpass.query(query, budgetMs, readTimeoutMs)
        }

    private data class Cell(val latIndex: Int, val lonIndex: Int)

    private data class CachedEvents(
        val events: List<OsmRoadEvent>,
        val fetchedAtMs: Long,
    )

    private val lock = Any()
    private val cache = object : LinkedHashMap<Cell, CachedEvents>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Cell, CachedEvents>?): Boolean =
            size > CACHE_MAX_ENTRIES
    }

    internal fun clearCache() {
        synchronized(lock) { cache.clear() }
    }

    /** Carga los avisos cercanos a un punto; devuelve solo los que están en las celdas pedidas. */
    fun loadAround(
        latitude: Double,
        longitude: Double,
        latDelta: Double = 0.015,
    ): List<OsmRoadEvent> {
        if (!latitude.isFinite() || !longitude.isFinite()) return emptyList()
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.2)
        val lonDelta = (latDelta / cosLat).coerceAtMost(0.2)
        val south = (latitude - latDelta).coerceAtLeast(-90.0)
        val north = (latitude + latDelta).coerceAtMost(90.0)
        val west = (longitude - lonDelta).coerceAtLeast(-180.0)
        val east = (longitude + lonDelta).coerceAtMost(180.0)
        val result = ArrayList<OsmRoadEvent>()
        val seen = HashSet<Long>()
        for (cell in cellsForBounds(south, west, north, east)) {
            for (event in loadCell(cell)) {
                if (seen.add(event.id)) result.add(event)
            }
        }
        return result.take(MAX_EVENTS)
    }

    private fun cellsForBounds(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): List<Cell> {
        val minLat = floor(south / CELL_SPAN_DEGREES).toInt()
        val maxLat = floor(north / CELL_SPAN_DEGREES).toInt()
        val minLon = floor(west / CELL_SPAN_DEGREES).toInt()
        val maxLon = floor(east / CELL_SPAN_DEGREES).toInt()
        val cells = ArrayList<Cell>()
        for (latIndex in minLat..maxLat) {
            for (lonIndex in minLon..maxLon) {
                cells.add(Cell(latIndex, lonIndex))
                if (cells.size >= 9) return cells
            }
        }
        return cells
    }

    private fun loadCell(cell: Cell): List<OsmRoadEvent> {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val cached = cache[cell]
            if (cached != null && now - cached.fetchedAtMs in 0..CACHE_TTL_MS) return cached.events
        }
        val cellSouth = cell.latIndex * CELL_SPAN_DEGREES - CELL_PADDING_DEGREES
        val cellNorth = (cell.latIndex + 1) * CELL_SPAN_DEGREES + CELL_PADDING_DEGREES
        val cellWest = cell.lonIndex * CELL_SPAN_DEGREES - CELL_PADDING_DEGREES
        val cellEast = (cell.lonIndex + 1) * CELL_SPAN_DEGREES + CELL_PADDING_DEGREES
        val query = buildQuery(cellSouth, cellWest, cellNorth, cellEast)
        return try {
            val body = queryRunner(query, QUERY_BUDGET_MS, QUERY_READ_TIMEOUT_MS)
            val events = parse(body)
            synchronized(lock) {
                cache[cell] = CachedEvents(events, System.currentTimeMillis())
            }
            events
        } catch (_: IOException) {
            synchronized(lock) { cache[cell]?.events ?: emptyList() }
        } catch (_: RuntimeException) {
            synchronized(lock) { cache[cell]?.events ?: emptyList() }
        }
    }

    internal fun buildQuery(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): String {
        val bbox = "$south,$west,$north,$east"
        return "[out:json][timeout:20];\n(\n" +
            "  way[\"highway\"=\"construction\"]($bbox);\n" +
            "  way[\"highway\"~\"$HIGHWAY_REGEX\"][\"construction\"~\"^(${CONSTRUCTION_TYPES.joinToString("|")})$\"]($bbox);\n" +
            "  node[\"highway\"=\"construction\"]($bbox);\n" +
            ");\nout tags center 150;\n"
    }

    internal fun parse(body: String): List<OsmRoadEvent> {
        val root = JSONObject(body)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val events = ArrayList<OsmRoadEvent>()
        val seen = HashSet<Long>()
        for (index in 0 until elements.length()) {
            val element = elements.optJSONObject(index) ?: continue
            val id = element.optLong("id", 0L)
            if (id <= 0L || !seen.add(id)) continue
            val type = element.optString("type")
            if (type != "way" && type != "node") continue
            val tags = element.optJSONObject("tags") ?: continue
            val highway = tags.optString("highway").takeIf { it.isNotBlank() }
            val construction = tags.optString("construction").takeIf { it.isNotBlank() }
            val isConstruction = highway == "construction"
            val isRoadWork = isConstruction || (
                highway != null &&
                    highway.matches(Regex(HIGHWAY_REGEX)) &&
                    construction in CONSTRUCTION_TYPES
                )
            if (!isRoadWork) continue
            val center = element.optJSONObject("center")
            val latitude = center?.optDouble("lat", Double.NaN)?.takeIf { it.isFinite() }
                ?: element.optDouble("lat", Double.NaN)
            val longitude = center?.optDouble("lon", Double.NaN)?.takeIf { it.isFinite() }
                ?: element.optDouble("lon", Double.NaN)
            if (!latitude.isFinite() || !longitude.isFinite()) continue
            val access = tags.optString("access").lowercase()
            val motorVehicle = tags.optString("motor_vehicle").lowercase()
            val vehicle = tags.optString("vehicle").lowercase()
            val closure = access == "no" || access == "private" ||
                motorVehicle == "no" || vehicle == "no"
            val name = tags.optString("name").takeIf { it.isNotBlank() }
            val openingDate = tags.optString("opening_date").takeIf { it.isNotBlank() }
            val note = tags.optString("note").takeIf { it.isNotBlank() }
                ?: tags.optString("description").takeIf { it.isNotBlank() }
            events.add(
                OsmRoadEvent(
                    id = id,
                    kind = if (closure) "closure" else "works",
                    latitude = latitude,
                    longitude = longitude,
                    name = name,
                    openingDate = openingDate,
                    note = note,
                ),
            )
            if (events.size >= MAX_EVENTS) break
        }
        return events
    }
}
