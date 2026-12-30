package com.nvgps.app.navigation

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

data class OsmWay(
    val id: Long,
    val tags: Map<String, String>,
    val nodes: List<LatLng>,
)

data class OsmJunction(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val ref: String?,
    val name: String?,
)

data class OsmRoadResponse(
    val ways: List<OsmWay> = emptyList(),
    val cameras: List<SpeedCamera> = emptyList(),
    val junctions: List<OsmJunction> = emptyList(),
    val signals: List<TrafficSignal> = emptyList(),
)

/** Devuelve los datos OSM guardados para una ruta en zonas descargadas, sin usar Internet. */
fun interface OfflineOsmProvider {
    fun load(route: RouteResult): OsmRoadResponse?
}

/**
 * Enriquece una ruta con datos abiertos de OpenStreetMap obtenidos por Overpass:
 * límite de velocidad (`maxspeed`), carriles (`turn:lanes`), destinos/señales
 * (`destination*`, `highway=motorway_junction`) y radares (`highway=speed_camera`).
 *
 * Todo es aproximado y depende de la cobertura de OSM; si Overpass falla, la
 * ruta se mantiene sin estos datos.
 */
object OsmRoadData {
    private const val ROUTE_BUDGET_MS = 7_000L
    private const val MAX_CHUNKS = 12
    private const val CHUNK_SPAN_DEGREES = 0.12
    private const val BBOX_PADDING_DEGREES = 0.0015
    private const val WAY_MATCH_METERS = 32.0
    private const val CAMERA_MATCH_METERS = 42.0
    private const val SIGNAL_MATCH_METERS = 28.0
    private const val MAX_SIGNALS = 400
    private const val JUNCTION_MATCH_METERS = 50.0
    private const val APPROACH_METERS = 30.0
    private const val TOUCH_TOLERANCE_METERS = 22.0

    /**
     * Consulta Overpass y aplica los datos a la ruta. Si Overpass falla o no responde,
     * usa [offlineData] de las zonas descargadas. Nunca lanza: si no hay datos, devuelve [route].
     */
    fun enrichSync(route: RouteResult, offlineData: OsmRoadResponse? = null): RouteResult {
        if (route.geometry.size < 2) return route
        val fallback = offlineData?.takeIf { it.hasData() }
        val query = buildRoadQuery(route)
        val online = if (query != null) {
            try {
                val body = OsmOverpass.query(query, ROUTE_BUDGET_MS)
                runCatching { parseResponse(body) }.getOrNull()
            } catch (error: Exception) {
                android.util.Log.w("NvGpsOsm", "Sin datos de vía OSM: ${error.message}")
                null
            }
        } else {
            null
        }
        val data = when {
            online != null && fallback != null -> mergeResponses(online, fallback)
            online != null -> online.takeIf { it.hasData() }
            else -> fallback
        } ?: return route
        return apply(route, data)
    }

    internal fun OsmRoadResponse.hasData(): Boolean =
        ways.isNotEmpty() || cameras.isNotEmpty() || junctions.isNotEmpty() || signals.isNotEmpty()

    /** Une la respuesta en línea con la guardada; la en línea tiene prioridad por id. */
    internal fun mergeResponses(
        primary: OsmRoadResponse,
        fallback: OsmRoadResponse,
    ): OsmRoadResponse {
        val ways = LinkedHashMap<Long, OsmWay>()
        fallback.ways.forEach { way -> ways[way.id] = way }
        primary.ways.forEach { way -> ways[way.id] = way }
        val cameras = LinkedHashMap<Long, SpeedCamera>()
        fallback.cameras.forEach { camera -> cameras[camera.id] = camera }
        primary.cameras.forEach { camera -> cameras[camera.id] = camera }
        val junctions = LinkedHashMap<Long, OsmJunction>()
        fallback.junctions.forEach { junction -> junctions[junction.id] = junction }
        primary.junctions.forEach { junction -> junctions[junction.id] = junction }
        val signals = LinkedHashMap<Long, TrafficSignal>()
        fallback.signals.forEach { signal -> signals[signal.id] = signal }
        primary.signals.forEach { signal -> signals[signal.id] = signal }
        return OsmRoadResponse(
            ways = ways.values.toList(),
            cameras = cameras.values.toList(),
            junctions = junctions.values.toList(),
            signals = signals.values.toList(),
        )
    }

    /** Consulta Overpass para una zona descargada: solo límites de velocidad y radares. */
    fun buildRoadQueryForBounds(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): String {
        val bbox = "$south,$west,$north,$east"
        return "[out:json][timeout:20];\n(\n" +
            "  way[\"highway\"][\"maxspeed\"]($bbox);\n" +
            "  node[\"highway\"=\"speed_camera\"]($bbox);\n" +
            ");\nout tags geom;"
    }

    internal fun buildRoadQuery(route: RouteResult): String? {
        val chunks = routeChunks(route.geometry)
        if (chunks.isEmpty()) return null
        val filters = listOf(
            "way[\"highway\"][\"maxspeed\"]",
            "way[\"highway\"][\"turn:lanes\"]",
            "way[\"highway\"][\"turn:lanes:forward\"]",
            "way[\"highway\"][\"turn:lanes:backward\"]",
            "way[\"highway\"][\"destination\"]",
            "way[\"highway\"][\"destination:ref\"]",
            "node[\"highway\"=\"motorway_junction\"]",
            "node[\"highway\"=\"speed_camera\"]",
            "node[\"highway\"=\"traffic_signals\"]",
        )
        val builder = StringBuilder("[out:json][timeout:8];\n(\n")
        for (chunk in chunks) {
            val bbox = "${chunk.south},${chunk.west},${chunk.north},${chunk.east}"
            for (filter in filters) {
                builder.append("  ").append(filter).append("(").append(bbox).append(");\n")
            }
        }
        builder.append(");\nout tags geom;")
        return builder.toString()
    }

    private data class BBox(
        val south: Double,
        val west: Double,
        val north: Double,
        val east: Double,
    )

    private fun routeChunks(geometry: List<LatLng>): List<BBox> {
        if (geometry.isEmpty()) return emptyList()
        val cumulative = DoubleArray(geometry.size)
        for (index in 1 until geometry.size) {
            cumulative[index] = cumulative[index - 1] +
                haversineMeters(geometry[index - 1], geometry[index])
        }
        val total = cumulative.last()
        val overall = bboxOf(geometry)
        val span = max(overall.north - overall.south, overall.east - overall.west)
        val chunks: List<BBox> = if (total <= 0.0) {
            listOf(overall)
        } else {
            val count = ceil(span / CHUNK_SPAN_DEGREES).toInt().coerceIn(1, MAX_CHUNKS)
            val result = ArrayList<BBox>(count)
            val current = ArrayList<LatLng>()
            var made = 0
            for (index in geometry.indices) {
                current.add(geometry[index])
                val nextEnd = total * (made + 1) / count
                val reached = index == geometry.lastIndex ||
                    (index + 1 < geometry.size && cumulative[index + 1] >= nextEnd)
                if (reached && current.isNotEmpty()) {
                    result.add(bboxOf(current))
                    current.clear()
                    made += 1
                }
            }
            if (current.isNotEmpty()) result.add(bboxOf(current))
            result
        }
        return chunks.distinct()
    }

    private fun bboxOf(points: List<LatLng>): BBox {
        var south = Double.MAX_VALUE
        var north = -Double.MAX_VALUE
        var west = Double.MAX_VALUE
        var east = -Double.MAX_VALUE
        for (point in points) {
            south = minOf(south, point.latitude)
            north = maxOf(north, point.latitude)
            west = minOf(west, point.longitude)
            east = maxOf(east, point.longitude)
        }
        return BBox(
            south = (south - BBOX_PADDING_DEGREES).coerceAtLeast(-90.0),
            west = (west - BBOX_PADDING_DEGREES).coerceAtLeast(-180.0),
            north = (north + BBOX_PADDING_DEGREES).coerceAtMost(90.0),
            east = (east + BBOX_PADDING_DEGREES).coerceAtMost(180.0),
        )
    }

    /** Lee la respuesta JSON de Overpass (`out tags geom`). */
    fun parseResponse(body: String): OsmRoadResponse {
        val root = JSONObject(body)
        val elements = root.optJSONArray("elements") ?: JSONArray()
        val ways = ArrayList<OsmWay>()
        val cameras = ArrayList<SpeedCamera>()
        val junctions = ArrayList<OsmJunction>()
        val signals = ArrayList<TrafficSignal>()
        for (index in 0 until elements.length()) {
            val element = elements.optJSONObject(index) ?: continue
            val id = element.optLong("id", 0L)
            if (id <= 0L) continue
            val type = element.optString("type")
            val tags = readTags(element.optJSONObject("tags"))
            when (type) {
                "way" -> {
                    if (tags["highway"].isNullOrBlank()) continue
                    val geometry = element.optJSONArray("geometry") ?: continue
                    val nodes = ArrayList<LatLng>(geometry.length())
                    for (nodeIndex in 0 until geometry.length()) {
                        val point = geometry.optJSONObject(nodeIndex) ?: continue
                        val latitude = point.optDouble("lat", Double.NaN)
                        val longitude = point.optDouble("lon", Double.NaN)
                        if (latitude.isFinite() && longitude.isFinite()) {
                            nodes.add(LatLng(latitude, longitude))
                        }
                    }
                    if (nodes.size >= 2) ways.add(OsmWay(id, tags, nodes))
                }
                "node" -> {
                    val latitude = element.optDouble("lat", Double.NaN)
                    val longitude = element.optDouble("lon", Double.NaN)
                    if (!latitude.isFinite() || !longitude.isFinite()) continue
                    when (tags["highway"]) {
                        "speed_camera" -> cameras.add(
                            SpeedCamera(
                                id = id,
                                latitude = latitude,
                                longitude = longitude,
                                name = tags["name"].orNullIfBlank() ?: tags["ref"].orNullIfBlank(),
                                speedLimitKmh = parseSpeedLimitKmh(
                                    tags["maxspeed"] ?: tags["maxspeed:forward"],
                                ),
                            ),
                        )
                        "motorway_junction" -> junctions.add(
                            OsmJunction(
                                id = id,
                                latitude = latitude,
                                longitude = longitude,
                                ref = tags["ref"].orNullIfBlank(),
                                name = tags["name"].orNullIfBlank(),
                            ),
                        )
                        "traffic_signals" -> signals.add(
                            TrafficSignal(
                                id = id,
                                latitude = latitude,
                                longitude = longitude,
                            ),
                        )
                    }
                }
            }
        }
        return OsmRoadResponse(ways, cameras, junctions, signals)
    }

    private fun readTags(tagsObject: JSONObject?): Map<String, String> {
        if (tagsObject == null) return emptyMap()
        val tags = HashMap<String, String>()
        val keys = tagsObject.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = tagsObject.optString(key).trim()
            if (value.isNotEmpty()) tags[key] = value
        }
        return tags
    }

    /** Aplica los datos OSM ya leídos a los pasos y radares de la ruta. */
    internal fun apply(route: RouteResult, data: OsmRoadResponse): RouteResult {
        if (route.geometry.size < 2) return route
        val index = RouteIndex(route.geometry)
        // Una zona descargada puede traer miles de vías: se descartan las que quedan lejos de la ruta.
        val south = route.geometry.minOf { it.latitude } - BBOX_PADDING_DEGREES
        val north = route.geometry.maxOf { it.latitude } + BBOX_PADDING_DEGREES
        val west = route.geometry.minOf { it.longitude } - BBOX_PADDING_DEGREES
        val east = route.geometry.maxOf { it.longitude } + BBOX_PADDING_DEGREES
        fun inside(latitude: Double, longitude: Double): Boolean =
            latitude in south..north && longitude in west..east
        val ways = data.ways.filter { way -> way.nodes.any { inside(it.latitude, it.longitude) } }
        val camerasInBounds = data.cameras.filter { inside(it.latitude, it.longitude) }
        val junctionsInBounds = data.junctions.filter { inside(it.latitude, it.longitude) }
        val signalsInBounds = data.signals.filter { inside(it.latitude, it.longitude) }
        val matchedWays = ArrayList<MatchedWay>()
        for (way in ways) {
            var minProgress = Double.MAX_VALUE
            var maxProgress = -Double.MAX_VALUE
            var matched = false
            for (node in way.nodes) {
                val nearest = index.nearest(node.latitude, node.longitude)
                if (nearest.distanceMeters <= WAY_MATCH_METERS) {
                    matched = true
                    if (nearest.progressMeters < minProgress) minProgress = nearest.progressMeters
                    if (nearest.progressMeters > maxProgress) maxProgress = nearest.progressMeters
                }
            }
            if (matched) matchedWays.add(MatchedWay(way, minProgress, maxProgress))
        }
        val forwardById = HashMap<Long, Boolean>()
        for (matched in matchedWays) {
            val first = matched.way.nodes.first()
            val last = matched.way.nodes.last()
            forwardById[matched.way.id] =
                index.nearest(last.latitude, last.longitude).progressMeters >=
                index.nearest(first.latitude, first.longitude).progressMeters
        }

        val cameras = ArrayList<SpeedCamera>()
        for (camera in camerasInBounds) {
            val nearest = index.nearest(camera.latitude, camera.longitude)
            if (nearest.distanceMeters > CAMERA_MATCH_METERS) continue
            val limit = camera.speedLimitKmh ?: matchedWays
                .filter { it.touches(nearest.progressMeters, TOUCH_TOLERANCE_METERS) }
                .minByOrNull { abs(it.centerProgress - nearest.progressMeters) }
                ?.let { speedLimitFor(it.way, forwardById[it.way.id] ?: true) }
            cameras.add(
                camera.copy(
                    routeProgressMeters = nearest.progressMeters,
                    speedLimitKmh = limit,
                ),
            )
        }
        val uniqueCameras = cameras.distinctBy { it.id }.sortedBy { it.routeProgressMeters }

        val signals = signalsInBounds.mapNotNull { signal ->
            val nearest = index.nearest(signal.latitude, signal.longitude)
            if (nearest.distanceMeters <= SIGNAL_MATCH_METERS) signal else null
        }.distinctBy { it.id }.take(MAX_SIGNALS)

        val newSteps = ArrayList<RouteStep>(route.steps.size)
        for (stepIndex in route.steps.indices) {
            val step = route.steps[stepIndex]
            val stepStart = step.startDistanceMeters
            val stepEnd = max(step.startDistanceMeters, step.endDistanceMeters)
            val hasLength = stepEnd - stepStart > 0.5
            if (!hasLength) {
                newSteps.add(step)
                continue
            }
            val mid = (stepStart + stepEnd) / 2.0
            val stepWays = matchedWays.filter { it.overlaps(stepStart, stepEnd) }
            val speedWay = stepWays
                .filter { speedLimitFor(it.way, forwardById[it.way.id] ?: true) != null }
                .minByOrNull { abs(it.centerProgress - mid) }
            val speedLimit = speedWay?.let {
                speedLimitFor(it.way, forwardById[it.way.id] ?: true)
            }

            val laneHint = if (stepIndex > 0) {
                val approach = (stepStart - APPROACH_METERS).coerceAtLeast(0.0)
                matchedWays
                    .filter { it.touches(approach, TOUCH_TOLERANCE_METERS) }
                    .mapNotNull { matched ->
                        val hint = turnLanesFor(matched.way, forwardById[matched.way.id] ?: true)
                        if (hint == null) null else abs(matched.centerProgress - approach) to hint
                    }
                    .minByOrNull { it.first }
                    ?.second
            } else {
                null
            }

            val junction = junctionsInBounds.mapNotNull { candidate ->
                val nearest = index.nearest(candidate.latitude, candidate.longitude)
                if (
                    nearest.distanceMeters <= JUNCTION_MATCH_METERS &&
                    abs(nearest.progressMeters - stepStart) <= 35.0
                ) {
                    candidate to abs(nearest.progressMeters - stepStart)
                } else {
                    null
                }
            }.minByOrNull { it.second }?.first
            val signpost = if (stepIndex > 0) {
                junction?.let { formatJunctionSignpost(it) }
                    ?: speedWay?.let { way ->
                        formatSignpost(
                            destination = way.way.tags["destination"],
                            destinationRef = way.way.tags["destination:ref"],
                            junctionRef = way.way.tags["junction:ref"],
                        )
                    }
            } else {
                null
            }

            newSteps.add(
                step.copy(
                    speedLimitKmh = step.speedLimitKmh ?: speedLimit,
                    laneHint = step.laneHint ?: laneHint,
                    signpost = step.signpost ?: signpost,
                ),
            )
        }

        return route.copy(
            steps = newSteps,
            speedCameras = uniqueCameras,
            trafficSignals = signals,
        )
    }

    private data class MatchedWay(
        val way: OsmWay,
        val minProgress: Double,
        val maxProgress: Double,
    ) {
        val centerProgress: Double get() = (minProgress + maxProgress) / 2.0

        fun overlaps(start: Double, end: Double): Boolean =
            minProgress <= end + TOUCH_TOLERANCE_METERS &&
                maxProgress >= start - TOUCH_TOLERANCE_METERS

        fun touches(progress: Double, tolerance: Double): Boolean =
            progress >= minProgress - tolerance && progress <= maxProgress + tolerance
    }

    private class RouteIndex(private val geometry: List<LatLng>) {
        private val cumulative = DoubleArray(geometry.size)
        private val cosLat = cos(Math.toRadians(geometry[geometry.size / 2].latitude))

        data class Nearest(val progressMeters: Double, val distanceMeters: Double)

        init {
            for (index in 1 until geometry.size) {
                cumulative[index] = cumulative[index - 1] +
                    haversineMeters(geometry[index - 1], geometry[index])
            }
        }

        fun nearest(latitude: Double, longitude: Double): Nearest {
            val px = longitude * 111_320.0 * cosLat
            val py = latitude * 110_540.0
            if (geometry.size == 1) {
                val ax = geometry[0].longitude * 111_320.0 * cosLat
                val ay = geometry[0].latitude * 110_540.0
                return Nearest(0.0, kotlin.math.hypot(px - ax, py - ay))
            }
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
                val distance = kotlin.math.hypot(px - (ax + vx * t), py - (ay + vy * t))
                if (distance < bestDistance) {
                    bestDistance = distance
                    bestProgress = cumulative[index] + segmentLength * t
                }
            }
            return Nearest(bestProgress, bestDistance)
        }
    }

    /** Convierte `maxspeed` de OSM a km/h. Devuelve null para valores no numéricos. */
    fun parseSpeedLimitKmh(raw: String?): Int? {
        val text = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
        if (text.isEmpty()) return null
        if (text in NON_NUMERIC_SPEEDS) return null
        val match = SPD_REGEX.find(text) ?: return null
        val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val kmh = if (text.contains("mph")) value * 1.609344 else value
        if (!kmh.isFinite() || kmh <= 0.0 || kmh > 300.0) return null
        return kmh.roundToInt()
    }

    private val NON_NUMERIC_SPEEDS = setOf(
        "none", "signals", "variable", "unknown", "walk", "shared", "no",
    )
    private val SPD_REGEX = Regex("(\\d+(?:[.,]\\d+)?)")

    private fun speedLimitFor(way: OsmWay, forwardAlongRoute: Boolean): Int? {
        val tags = way.tags
        val raw = if (forwardAlongRoute) {
            tags["maxspeed:forward"] ?: tags["maxspeed"]
        } else {
            tags["maxspeed:backward"] ?: tags["maxspeed"]
        }
        return parseSpeedLimitKmh(raw)
    }

    private fun turnLanesFor(way: OsmWay, forwardAlongRoute: Boolean): String? {
        val tags = way.tags
        val raw = if (forwardAlongRoute) {
            tags["turn:lanes:forward"] ?: tags["turn:lanes"]
        } else {
            tags["turn:lanes:backward"] ?: tags["turn:lanes"]
        }
        return parseTurnLanes(raw)
    }

    /** Traduce `turn:lanes` de OSM a una pista breve en español. */
    fun parseTurnLanes(raw: String?): String? {
        val text = raw?.trim() ?: return null
        if (text.isEmpty()) return null
        val lanes = ArrayList<String>()
        for (laneRaw in text.split('|')) {
            val parts = ArrayList<String>()
            for (tokenRaw in laneRaw.split(';')) {
                val token = tokenRaw.trim().lowercase(Locale.ROOT)
                val label = TURN_LABELS[token] ?: continue
                if (label !in parts) parts.add(label)
            }
            if (parts.isNotEmpty()) lanes.add(parts.joinToString(" y "))
            if (lanes.size >= 4) break
        }
        return lanes.joinToString(" | ").takeIf { it.isNotEmpty() }
    }

    private val TURN_LABELS = mapOf(
        "through" to "recto",
        "left" to "izquierda",
        "slight_left" to "izquierda",
        "sharp_left" to "izquierda",
        "merge_to_left" to "izquierda",
        "right" to "derecha",
        "slight_right" to "derecha",
        "sharp_right" to "derecha",
        "merge_to_right" to "derecha",
        "reverse" to "cambio de sentido",
        "uturn" to "cambio de sentido",
    )

    /** Da formato a destinos y referencias de un cartel OSM. */
    fun formatSignpost(
        destination: String?,
        destinationRef: String?,
        junctionRef: String?,
    ): String? {
        val destinations = splitValues(destination).joinToString(", ")
        val refs = (splitValues(destinationRef) + splitValues(junctionRef))
            .distinct()
            .joinToString(", ")
        return when {
            destinations.isNotEmpty() && refs.isNotEmpty() -> "$destinations ($refs)"
            destinations.isNotEmpty() -> destinations
            refs.isNotEmpty() -> refs
            else -> null
        }
    }

    private fun formatJunctionSignpost(junction: OsmJunction): String? {
        val parts = ArrayList<String>()
        junction.ref?.let { ref -> parts.add("Salida $ref") }
        junction.name?.takeIf { it.isNotBlank() && it != junction.ref }?.let { name -> parts.add(name) }
        return parts.joinToString(" · ").takeIf { it.isNotEmpty() }
    }

    private fun splitValues(raw: String?): List<String> =
        raw.orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }

    private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
