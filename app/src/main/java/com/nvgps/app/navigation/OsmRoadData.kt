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

/** Paso de peatones de OpenStreetMap (`highway=crossing` o `footway=crossing`). */
data class OsmCrossing(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
)

/** Tipo de señal de tráfico de OpenStreetMap que se muestra en el mapa. */
enum class TrafficSignKind(val key: String) {
    STOP("stop"),
    GIVE_WAY("give_way"),
}

/** Señal de tráfico de OpenStreetMap (`highway=stop` o `highway=give_way`). */
data class TrafficSign(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val kind: TrafficSignKind,
)

data class OsmRoadResponse(
    val ways: List<OsmWay> = emptyList(),
    val cameras: List<SpeedCamera> = emptyList(),
    val junctions: List<OsmJunction> = emptyList(),
    val signals: List<TrafficSignal> = emptyList(),
    val averageSpeedZones: List<AverageSpeedZone> = emptyList(),
    val crossings: List<OsmCrossing> = emptyList(),
    val trafficSigns: List<TrafficSign> = emptyList(),
)

/** Devuelve los datos OSM guardados para una ruta en zonas descargadas, sin usar Internet. */
fun interface OfflineOsmProvider {
    fun load(route: RouteResult): OsmRoadResponse?
}

internal fun OsmRoadResponse.hasData(): Boolean =
    ways.isNotEmpty() || cameras.isNotEmpty() || junctions.isNotEmpty() ||
        signals.isNotEmpty() || averageSpeedZones.isNotEmpty() || trafficSigns.isNotEmpty()

/** Para el mapa los pasos de peatones ya son un dato útil por sí solos. */
internal fun OsmRoadResponse.hasMapData(): Boolean = hasData() || crossings.isNotEmpty()

/**
 * Enriquece una ruta con datos abiertos de OpenStreetMap obtenidos por Overpass:
 * límite de velocidad (`maxspeed`), carriles (`turn:lanes`), destinos/señales
 * (`destination*`, `highway=motorway_junction`) y radares (`highway=speed_camera`).
 *
 * Todo es aproximado y depende de la cobertura de OSM; si Overpass falla, la
 * ruta se mantiene sin estos datos.
 */
object OsmRoadData {
    private const val ROUTE_BUDGET_MS = 5_000L
    private const val ROUTE_READ_TIMEOUT_MS = 4_500
    private const val MAX_CHUNKS = 12
    private const val CHUNK_SPAN_DEGREES = 0.12
    private const val BBOX_PADDING_DEGREES = 0.0015
    private const val WAY_MATCH_METERS = 32.0
    private const val CAMERA_MATCH_METERS = 42.0
    private const val ZONE_MATCH_METERS = 45.0
    private const val ZONE_MIN_LENGTH_METERS = 15.0
    private const val SIGNAL_MATCH_METERS = 28.0
    private const val MAX_SIGNALS = 400
    private const val SIGN_MIN_LENGTH_METERS = 2.0
    private const val SIGN_MIN_MATCHED_FRACTION = 0.5
    private const val SIGN_WAY_MAX_DISTANCE_METERS = 6.0
    private const val SIGN_BREAK_EPSILON_METERS = 0.5
    private const val MAX_SPEED_LIMIT_SIGNS = 240
    private const val JUNCTION_MATCH_METERS = 50.0
    private const val APPROACH_METERS = 30.0
    private const val TOUCH_TOLERANCE_METERS = 22.0

    /**
     * Aplica solo los datos OSM locales (zonas descargadas), sin consultar la red.
     * Nunca lanza: si no hay datos, devuelve [route].
     */
    fun enrichLocal(route: RouteResult, offlineData: OsmRoadResponse? = null): RouteResult {
        if (route.geometry.size < 2) return route
        val local = offlineData?.takeIf { it.hasData() } ?: return route
        return apply(route, local)
    }

    /**
     * Consulta Overpass y devuelve la ruta enriquecida. Devuelve null si no hay datos
     * en línea para no reemplazar una ruta ya visible. Nunca lanza.
     */
    fun enrichOnline(route: RouteResult, offlineData: OsmRoadResponse? = null): RouteResult? {
        if (route.geometry.size < 2) return null
        val online = fetchOnlineData(route) ?: return null
        val local = offlineData?.takeIf { it.hasData() }
        val data = if (local != null) mergeResponses(online, local) else online
        return apply(route, data)
    }

    /**
     * Consulta Overpass y aplica los datos a la ruta. Si Overpass falla o no responde,
     * usa [offlineData] de las zonas descargadas. Nunca lanza: si no hay datos, devuelve [route].
     */
    fun enrichSync(route: RouteResult, offlineData: OsmRoadResponse? = null): RouteResult {
        if (route.geometry.size < 2) return route
        val local = offlineData?.takeIf { it.hasData() }
        val online = fetchOnlineData(route)
        val data = when {
            online != null && local != null -> mergeResponses(online, local)
            online != null -> online
            else -> local
        } ?: return route
        return apply(route, data)
    }

    private fun fetchOnlineData(route: RouteResult): OsmRoadResponse? {
        val query = buildRoadQuery(route) ?: return null
        return try {
            val body = OsmOverpass.query(query, ROUTE_BUDGET_MS, ROUTE_READ_TIMEOUT_MS)
            runCatching { parseResponse(body) }.getOrNull()?.takeIf { it.hasData() }
        } catch (error: Exception) {
            android.util.Log.w("NvGpsOsm", "Sin datos de vía OSM: ${error.message}")
            null
        }
    }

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
        val crossings = LinkedHashMap<Long, OsmCrossing>()
        fallback.crossings.forEach { crossing -> crossings[crossing.id] = crossing }
        primary.crossings.forEach { crossing -> crossings[crossing.id] = crossing }
        val signs = LinkedHashMap<Long, TrafficSign>()
        fallback.trafficSigns.forEach { sign -> signs[sign.id] = sign }
        primary.trafficSigns.forEach { sign -> signs[sign.id] = sign }
        val zones = LinkedHashMap<String, AverageSpeedZone>()
        fallback.averageSpeedZones.forEach { zone -> zones[zone.id] = zone }
        primary.averageSpeedZones.forEach { zone -> zones[zone.id] = zone }
        return OsmRoadResponse(
            ways = ways.values.toList(),
            cameras = cameras.values.toList(),
            junctions = junctions.values.toList(),
            signals = signals.values.toList(),
            averageSpeedZones = zones.values.toList(),
            crossings = crossings.values.toList(),
            trafficSigns = signs.values.toList(),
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
            "  node[\"highway\"=\"traffic_signals\"]($bbox);\n" +
            "  node[\"highway\"=\"stop\"]($bbox);\n" +
            "  node[\"highway\"=\"give_way\"]($bbox);\n" +
            "  node[\"highway\"=\"speed_camera\"]($bbox);\n" +
            "  node[\"highway\"=\"traffic_signals\"][\"enforcement\"]($bbox);\n" +
            "  node[\"highway\"=\"traffic_signals\"][\"speed_camera\"]($bbox);\n" +
            "  node[\"enforcement\"~\"$NODE_ENFORCEMENT_REGEX\",i]($bbox);\n" +
            "  node[\"speed_camera\"]($bbox);\n" +
            "  way[\"enforcement\"=\"average_speed\"]($bbox);\n" +
            "  rel[\"type\"=\"enforcement\"][\"enforcement\"~\"$RELATION_ENFORCEMENT_REGEX\",i]($bbox);\n" +
            ");\nout body geom;"
    }

    private val LIMIT_FILTERS = listOf(
        "way[\"highway\"][\"maxspeed\"]",
    )

    private val CROSSING_FILTERS = listOf(
        "node[\"highway\"=\"crossing\"]",
        "node[\"footway\"=\"crossing\"]",
    )

    private const val NODE_ENFORCEMENT_REGEX =
        "mobile_speed_camera|mobile speed camera|red_light|redlight|red light|maxspeed|access|bus_lane|restricted_area|lane_violation"

    private const val RELATION_ENFORCEMENT_REGEX =
        "average_speed|average speed|maxspeed|traffic_signals|traffic signals|red_light|redlight|red light|mobile_speed_camera|mobile speed camera|access|bus_lane|restricted_area|lane_violation"

    private val DETAIL_FILTERS = listOf(
        "way[\"highway\"][\"turn:lanes\"]",
        "way[\"highway\"][\"turn:lanes:forward\"]",
        "way[\"highway\"][\"turn:lanes:backward\"]",
        "way[\"highway\"][\"destination\"]",
        "way[\"highway\"][\"destination:ref\"]",
        "node[\"highway\"=\"motorway_junction\"]",
        "node[\"highway\"=\"stop\"]",
        "node[\"highway\"=\"give_way\"]",
        "node[\"highway\"=\"speed_camera\"]",
        "node[\"highway\"=\"traffic_signals\"]",
        "node[\"enforcement\"~\"$NODE_ENFORCEMENT_REGEX\",i]",
        "node[\"speed_camera\"]",
        "way[\"enforcement\"=\"average_speed\"]",
        "rel[\"type\"=\"enforcement\"][\"enforcement\"~\"$RELATION_ENFORCEMENT_REGEX\",i]",
    )

    internal fun buildLimitsQuery(route: RouteResult): String? =
        buildLayerQueryFromGeometry(route.geometry, OsmDataLayer.LIMITS)

    internal fun buildDetailsQuery(route: RouteResult): String? =
        buildLayerQueryFromGeometry(route.geometry, OsmDataLayer.DETAILS)

    private fun buildLayerQueryFromGeometry(
        geometry: List<LatLng>,
        layer: OsmDataLayer,
    ): String? {
        val chunks = routeChunks(geometry)
        if (chunks.isEmpty()) return null
        return buildLayerQuery(chunks, layer)
    }

    /** Genera la consulta liviana (límites) o la pesada (carriles y radares) para varias cajas. */
    internal fun buildLayerQuery(boxes: List<BBox>, layer: OsmDataLayer): String {
        val filters = when (layer) {
            OsmDataLayer.LIMITS -> LIMIT_FILTERS + CROSSING_FILTERS
            OsmDataLayer.DETAILS -> DETAIL_FILTERS
        }
        val timeout = if (layer == OsmDataLayer.LIMITS) 5 else 8
        val builder = StringBuilder("[out:json][timeout:$timeout];\n(\n")
        for (box in boxes) {
            val bbox = "${box.south},${box.west},${box.north},${box.east}"
            for (filter in filters) {
                builder.append("  ").append(filter).append("(").append(bbox).append(");\n")
            }
        }
        builder.append(");\nout body geom;")
        return builder.toString()
    }

    internal fun buildRoadQuery(route: RouteResult): String? {
        val chunks = routeChunks(route.geometry)
        if (chunks.isEmpty()) return null
        val builder = StringBuilder("[out:json][timeout:8];\n(\n")
        for (chunk in chunks) {
            val bbox = "${chunk.south},${chunk.west},${chunk.north},${chunk.east}"
            for (filter in LIMIT_FILTERS + DETAIL_FILTERS) {
                builder.append("  ").append(filter).append("(").append(bbox).append(");\n")
            }
        }
        builder.append(");\nout body geom;")
        return builder.toString()
    }

    internal data class BBox(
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
        val nodeCameras = ArrayList<SpeedCamera>()
        val relationCameras = LinkedHashMap<Long, SpeedCamera>()
        val junctions = ArrayList<OsmJunction>()
        val signals = ArrayList<TrafficSignal>()
        val crossings = ArrayList<OsmCrossing>()
        val trafficSigns = ArrayList<TrafficSign>()
        val zones = ArrayList<AverageSpeedZone>()
        for (index in 0 until elements.length()) {
            val element = elements.optJSONObject(index) ?: continue
            val id = element.optLong("id", 0L)
            if (id <= 0L) continue
            val type = element.optString("type")
            val tags = readTags(element.optJSONObject("tags"))
            when (type) {
                "way" -> {
                    val geometry = element.optJSONArray("geometry") ?: continue
                    val nodes = parseGeometry(geometry)
                    if (nodes.size < 2) continue
                    val isAverageSpeed = tags["enforcement"]
                        ?.equals("average_speed", ignoreCase = true) == true
                    if (!tags["highway"].isNullOrBlank()) ways.add(OsmWay(id, tags, nodes))
                    if (isAverageSpeed) {
                        averageSpeedZoneForWay(id, tags, nodes)?.let { zone -> zones.add(zone) }
                    }
                }
                "relation" -> {
                    val isAverageSpeed = tags["enforcement"]
                        ?.equals("average_speed", ignoreCase = true) == true
                    val members = element.optJSONArray("members")
                    if (isAverageSpeed) {
                        parseAverageSpeedRelation(id, tags, members)
                            ?.let { zone -> zones.add(zone) }
                    } else {
                        buildEnforcementCameras(id, tags, readEnforcementMembers(members))
                            .forEach { camera -> relationCameras.putIfAbsent(camera.id, camera) }
                    }
                }
                "node" -> {
                    val latitude = element.optDouble("lat", Double.NaN)
                    val longitude = element.optDouble("lon", Double.NaN)
                    if (!latitude.isFinite() || !longitude.isFinite()) continue
                    speedCameraFromNode(id, latitude, longitude, tags)
                        ?.let { camera -> nodeCameras.add(camera) }
                    val isCrossing = tags["highway"] == "crossing" ||
                        tags["footway"] == "crossing"
                    if (isCrossing) {
                        crossings.add(
                            OsmCrossing(
                                id = id,
                                latitude = latitude,
                                longitude = longitude,
                            ),
                        )
                    }
                    when (tags["highway"]) {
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
                        "stop" -> trafficSigns.add(
                            TrafficSign(
                                id = id,
                                latitude = latitude,
                                longitude = longitude,
                                kind = TrafficSignKind.STOP,
                            ),
                        )
                        "give_way" -> trafficSigns.add(
                            TrafficSign(
                                id = id,
                                latitude = latitude,
                                longitude = longitude,
                                kind = TrafficSignKind.GIVE_WAY,
                            ),
                        )
                    }
                }
            }
        }
        val cameras = LinkedHashMap<Long, SpeedCamera>()
        nodeCameras.forEach { camera -> cameras[camera.id] = camera }
        relationCameras.forEach { (cameraId, camera) ->
            val existing = cameras[cameraId]
            if (existing == null || existing.type == null) cameras[cameraId] = camera
        }
        return OsmRoadResponse(
            ways = ways,
            cameras = cameras.values.toList(),
            junctions = junctions,
            signals = signals,
            averageSpeedZones = zones.distinctBy { it.id },
            crossings = crossings.distinctBy { it.id },
            trafficSigns = trafficSigns.distinctBy { it.id },
        )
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

    private fun parseGeometry(geometry: JSONArray): List<LatLng> {
        val nodes = ArrayList<LatLng>(geometry.length())
        for (index in 0 until geometry.length()) {
            val point = geometry.optJSONObject(index) ?: continue
            val latitude = point.optDouble("lat", Double.NaN)
            val longitude = point.optDouble("lon", Double.NaN)
            if (latitude.isFinite() && longitude.isFinite()) {
                nodes.add(LatLng(latitude, longitude))
            }
        }
        return nodes
    }

    /**
     * Tipo de cámara según las etiquetas OSM. `highway=speed_camera` sin tipo
     * adicional es una cámara fija. Se reconocen valores de `enforcement`
     * como `maxspeed`, `mobile_speed_camera`, `traffic_signals` y
     * `red_light_camera`, además de `speed_camera` y `speed_camera:type`.
     * Si la cámara controla velocidad y semáforo se marca `FIXED_RED_LIGHT`.
     * `enforcement=access` (carril bus, zona restringida o invasión de carril) se
     * marca `RESTRICTED`. `enforcement=toll` o `check` no son cámaras de tráfico.
     */
    fun parseCameraType(tags: Map<String, String>): SpeedCameraType? {
        val raw = listOf("speed_camera", "speed_camera:type", "speed_camera_type", "enforcement", "camera:type")
            .mapNotNull { key ->
                tags[key]?.trim()?.lowercase(Locale.ROOT)?.takeIf { value -> value.isNotEmpty() }
            }
            .joinToString("_")
            .replace('-', '_')
            .replace(' ', '_')
        val highway = tags["highway"]?.trim()?.lowercase(Locale.ROOT)
        val speedValue = tags["speed_camera"]?.trim()?.lowercase(Locale.ROOT)
        val mobile = (raw.contains("mobile") && !raw.contains("mobile_phone")) ||
            raw.contains("móvil") || raw.contains("movil")
        val redLight = raw.contains("red_light") || raw.contains("redlight") ||
            raw.contains("traffic_signals") || raw.contains("stop_lights")
        val speedEvidence = raw.contains("fixed") || raw.contains("fijo") ||
            raw.contains("stationary") || raw.contains("gatso") ||
            raw.contains("truvelo") || raw.contains("poliscan") ||
            raw.contains("hadecs") || raw.contains("maxspeed") ||
            raw.contains("speed_limit") || raw.contains("radar") ||
            speedValue == "yes" || speedValue == "true" || speedValue == "fixed" ||
            highway == "speed_camera"
        val restricted = raw.contains("access") || raw.contains("bus_lane") ||
            raw.contains("restricted_area") || raw.contains("lane_violation") ||
            raw.contains("turn_restriction")
        return when {
            raw.contains("average_speed") || raw.contains("specs") ||
                raw.contains("section") -> SpeedCameraType.AVERAGE_SPEED
            redLight && speedEvidence -> SpeedCameraType.FIXED_RED_LIGHT
            redLight -> SpeedCameraType.RED_LIGHT
            restricted -> SpeedCameraType.RESTRICTED
            mobile -> SpeedCameraType.MOBILE
            raw.contains("fixed") || raw.contains("fijo") || raw.contains("stationary") ||
                raw.contains("gatso") || raw.contains("truvelo") || raw.contains("poliscan") ||
                raw.contains("hadecs") || raw.contains("maxspeed") ||
                raw.contains("speed_camera") || raw == "speed" || raw == "speed_limit" ->
                SpeedCameraType.FIXED
            highway == "speed_camera" -> SpeedCameraType.FIXED
            else -> null
        }
    }

    /** Convierte un nodo OSM en cámara si sus etiquetas indican radar o cámara de semáforo. */
    internal fun speedCameraFromNode(
        id: Long,
        latitude: Double,
        longitude: Double,
        tags: Map<String, String>,
    ): SpeedCamera? {
        if (id <= 0L || !latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val highway = tags["highway"]?.trim()?.lowercase(Locale.ROOT)
        val type = parseCameraType(tags)
        val hasCameraTag = CAMERA_TAG_KEYS.any { key -> !tags[key].isNullOrBlank() }
        if (highway != "speed_camera" && !(hasCameraTag && type != null)) return null
        return SpeedCamera(
            id = id,
            latitude = latitude,
            longitude = longitude,
            name = tags["name"].orNullIfBlank() ?: tags["ref"].orNullIfBlank(),
            speedLimitKmh = parseSpeedLimitKmh(tags["maxspeed"] ?: tags["maxspeed:forward"]),
            type = type,
        )
    }

    private val CAMERA_TAG_KEYS = listOf(
        "enforcement", "speed_camera", "speed_camera:type", "speed_camera_type", "camera:type",
    )

    internal data class EnforcementMember(
        val type: String,
        val role: String = "",
        val point: LatLng? = null,
        val geometry: List<LatLng> = emptyList(),
        val id: Long = 0L,
    )

    internal fun averageSpeedZoneForWay(
        id: Long,
        tags: Map<String, String>,
        nodes: List<LatLng>,
    ): AverageSpeedZone? {
        if (tags["enforcement"]?.equals("average_speed", ignoreCase = true) != true) return null
        if (nodes.size < 2) return null
        return AverageSpeedZone(
            id = "w$id",
            path = nodes,
            speedLimitKmh = parseSpeedLimitKmh(tags["maxspeed"] ?: tags["maxspeed:forward"]),
            directional = false,
        )
    }

    /** Convierte los nodos `device` de una relación de control en cámaras con su tipo. */
    internal fun buildEnforcementCameras(
        relationId: Long,
        tags: Map<String, String>,
        members: List<EnforcementMember>,
    ): List<SpeedCamera> {
        val type = parseCameraType(tags) ?: return emptyList()
        if (type == SpeedCameraType.AVERAGE_SPEED) return emptyList()
        val name = tags["name"].orNullIfBlank() ?: tags["ref"].orNullIfBlank()
        val limit = parseSpeedLimitKmh(tags["maxspeed"] ?: tags["maxspeed:forward"])
        val cameras = ArrayList<SpeedCamera>()
        for (member in members) {
            if (member.type != "node" || member.role != "device") continue
            val point = member.point ?: continue
            if (!point.latitude.isFinite() || !point.longitude.isFinite()) continue
            if (point.latitude !in -90.0..90.0 || point.longitude !in -180.0..180.0) continue
            val id = member.id.takeIf { it > 0L } ?: relationId
            if (id <= 0L) continue
            cameras.add(
                SpeedCamera(
                    id = id,
                    latitude = point.latitude,
                    longitude = point.longitude,
                    name = name,
                    speedLimitKmh = limit,
                    type = type,
                ),
            )
        }
        return cameras.distinctBy { it.id }
    }

    internal fun buildAverageSpeedZone(
        id: Long,
        tags: Map<String, String>,
        members: List<EnforcementMember>,
    ): AverageSpeedZone? {
        val wayParts = ArrayList<List<LatLng>>()
        var fromPoint: LatLng? = null
        var toPoint: LatLng? = null
        for (member in members) {
            if (member.type == "node") {
                val point = member.point ?: continue
                when (member.role) {
                    "from" -> fromPoint = point
                    "to" -> toPoint = point
                }
            } else if (member.type == "way") {
                if (member.geometry.size >= 2) wayParts.add(member.geometry)
            }
        }
        var path = chainWays(wayParts) ?: return null
        if (fromPoint != null) {
            if (haversineMeters(path.first(), fromPoint) > haversineMeters(path.last(), fromPoint)) {
                path = path.reversed()
            }
        } else if (toPoint != null) {
            if (haversineMeters(path.last(), toPoint) > haversineMeters(path.first(), toPoint)) {
                path = path.reversed()
            }
        }
        return AverageSpeedZone(
            id = "r$id",
            path = path,
            speedLimitKmh = parseSpeedLimitKmh(tags["maxspeed"] ?: tags["maxspeed:forward"]),
            directional = fromPoint != null && toPoint != null,
        )
    }

    private fun parseAverageSpeedRelation(
        id: Long,
        tags: Map<String, String>,
        members: JSONArray?,
    ): AverageSpeedZone? = buildAverageSpeedZone(id, tags, readEnforcementMembers(members))

    private fun readEnforcementMembers(members: JSONArray?): List<EnforcementMember> {
        if (members == null) return emptyList()
        val parsed = ArrayList<EnforcementMember>()
        for (index in 0 until members.length()) {
            val member = members.optJSONObject(index) ?: continue
            val memberType = member.optString("type")
            val role = member.optString("role")
            val memberId = member.optLong("ref", 0L)
            if (memberType == "node") {
                val latitude = member.optDouble("lat", Double.NaN)
                val longitude = member.optDouble("lon", Double.NaN)
                if (!latitude.isFinite() || !longitude.isFinite()) continue
                parsed.add(
                    EnforcementMember(
                        type = "node",
                        role = role,
                        point = LatLng(latitude, longitude),
                        id = memberId,
                    ),
                )
            } else if (memberType == "way") {
                val geometry = member.optJSONArray("geometry") ?: continue
                val nodes = parseGeometry(geometry)
                if (nodes.size >= 2) {
                    parsed.add(
                        EnforcementMember(
                            type = "way",
                            role = role,
                            geometry = nodes,
                            id = memberId,
                        ),
                    )
                }
            }
        }
        return parsed
    }

    /** Une las vías de una relación en el tramo continuo más largo. */
    private fun chainWays(parts: List<List<LatLng>>): List<LatLng>? {
        if (parts.isEmpty()) return null
        if (parts.size == 1) return parts[0]
        val remaining = parts.toMutableList()
        var best: List<LatLng> = emptyList()
        while (remaining.isNotEmpty()) {
            val chain = ArrayList(remaining.removeAt(0))
            var extended = true
            while (extended && remaining.isNotEmpty()) {
                extended = false
                var bestIndex = -1
                var bestMode = 0
                var bestReverse = false
                var bestDistance = Double.MAX_VALUE
                for (index in remaining.indices) {
                    val candidate = remaining[index]
                    val first = candidate.first()
                    val last = candidate.last()
                    val options = listOf(
                        Triple(0, haversineMeters(chain.last(), first), false),
                        Triple(1, haversineMeters(chain.last(), last), true),
                        Triple(2, haversineMeters(chain.first(), last), false),
                        Triple(3, haversineMeters(chain.first(), first), true),
                    )
                    for ((mode, distance, reverse) in options) {
                        if (distance <= 40.0 && distance < bestDistance) {
                            bestDistance = distance
                            bestIndex = index
                            bestMode = mode
                            bestReverse = reverse
                        }
                    }
                }
                if (bestIndex >= 0) {
                    val next = remaining.removeAt(bestIndex)
                    val ordered = if (bestReverse) next.reversed() else next
                    if (bestMode < 2) {
                        val start = if (ordered.size > 1 && ordered.first() == chain.last()) 1 else 0
                        for (index in start until ordered.size) chain.add(ordered[index])
                    } else {
                        val end = if (ordered.size > 1 && ordered.last() == chain.first()) {
                            ordered.size - 1
                        } else {
                            ordered.size
                        }
                        val merged = ArrayList<LatLng>(ordered.size + chain.size)
                        merged.addAll(ordered.subList(0, end))
                        merged.addAll(chain)
                        chain.clear()
                        chain.addAll(merged)
                    }
                    extended = true
                }
            }
            if (chain.size > best.size) best = chain
        }
        return best.takeIf { it.size >= 2 }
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
            var maxNodeDistance = 0.0
            var wayLength = 0.0
            for (nodeIndex in way.nodes.indices) {
                val node = way.nodes[nodeIndex]
                if (nodeIndex > 0) wayLength += haversineMeters(way.nodes[nodeIndex - 1], node)
                val nearest = index.nearest(node.latitude, node.longitude)
                if (nearest.distanceMeters > maxNodeDistance) {
                    maxNodeDistance = nearest.distanceMeters
                }
                if (nearest.distanceMeters <= WAY_MATCH_METERS) {
                    matched = true
                    if (nearest.progressMeters < minProgress) minProgress = nearest.progressMeters
                    if (nearest.progressMeters > maxProgress) maxProgress = nearest.progressMeters
                }
            }
            if (matched) {
                matchedWays.add(
                    MatchedWay(
                        way = way,
                        minProgress = minProgress,
                        maxProgress = maxProgress,
                        wayLengthMeters = wayLength,
                        maxNodeDistanceMeters = maxNodeDistance,
                    ),
                )
            }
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

        val zonesInBounds = data.averageSpeedZones.filter { zone ->
            zone.path.any { point -> inside(point.latitude, point.longitude) }
        }
        val matchedZones = ArrayList<AverageSpeedZone>()
        for (zone in zonesInBounds) {
            if (zone.path.size < 2 || zone.id.isBlank()) continue
            var minProgress = Double.MAX_VALUE
            var maxProgress = -Double.MAX_VALUE
            var matchedPoints = 0
            for (point in zone.path) {
                val nearest = index.nearest(point.latitude, point.longitude)
                if (nearest.distanceMeters <= ZONE_MATCH_METERS) {
                    matchedPoints += 1
                    if (nearest.progressMeters < minProgress) minProgress = nearest.progressMeters
                    if (nearest.progressMeters > maxProgress) maxProgress = nearest.progressMeters
                }
            }
            if (matchedPoints < 2) continue
            val firstNearest = index.nearest(zone.path.first().latitude, zone.path.first().longitude)
            val lastNearest = index.nearest(zone.path.last().latitude, zone.path.last().longitude)
            val firstProgress = if (firstNearest.distanceMeters <= ZONE_MATCH_METERS) {
                firstNearest.progressMeters
            } else {
                minProgress
            }
            val lastProgress = if (lastNearest.distanceMeters <= ZONE_MATCH_METERS) {
                lastNearest.progressMeters
            } else {
                maxProgress
            }
            if (zone.directional && lastProgress <= firstProgress) continue
            val startProgress = if (zone.directional) firstProgress else minOf(firstProgress, lastProgress)
            val endProgress = if (zone.directional) lastProgress else maxOf(firstProgress, lastProgress)
            if (endProgress - startProgress < ZONE_MIN_LENGTH_METERS) continue
            matchedZones.add(
                zone.copy(routeStartMeters = startProgress, routeEndMeters = endProgress),
            )
        }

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

            val laneData = if (stepIndex > 0) {
                val approach = (stepStart - APPROACH_METERS).coerceAtLeast(0.0)
                matchedWays
                    .filter { it.touches(approach, TOUCH_TOLERANCE_METERS) }
                    .mapNotNull { matched ->
                        val raw = turnLanesRawFor(matched.way, forwardById[matched.way.id] ?: true)
                        val guide = parseLaneGuide(raw, step.type) ?: return@mapNotNull null
                        val hint = parseTurnLanes(raw)
                        Triple(abs(matched.centerProgress - approach), guide, hint)
                    }
                    .minByOrNull { it.first }
                    ?.let { it.second to it.third }
            } else {
                null
            }
            val laneGuide = laneData?.first
            val laneHint = laneData?.second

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
                    laneGuide = step.laneGuide ?: laneGuide,
                    signpost = step.signpost ?: signpost,
                ),
            )
        }

        return route.copy(
            steps = newSteps,
            speedCameras = uniqueCameras,
            speedLimitSigns = buildSpeedLimitSigns(matchedWays, forwardById),
            trafficSignals = signals,
            averageSpeedZones = matchedZones.distinctBy { it.id }
                .sortedBy { it.routeStartMeters ?: 0.0 },
        )
    }

    /**
     * Convierte los límites de las vías OSM que siguen la ruta en señales con su
     * distancia recorrida. Así se detectan cambios dentro de un mismo tramo.
     */
    private fun buildSpeedLimitSigns(
        matchedWays: List<MatchedWay>,
        forwardById: Map<Long, Boolean>,
    ): List<SpeedLimitSign> {
        data class Candidate(val start: Double, val end: Double, val limit: Int) {
            val center: Double get() = (start + end) / 2.0
        }
        val candidates = matchedWays.mapNotNull { matched ->
            val limit = speedLimitFor(matched.way, forwardById[matched.way.id] ?: true)
                ?.takeIf { it > 0 } ?: return@mapNotNull null
            if (matched.maxNodeDistanceMeters > SIGN_WAY_MAX_DISTANCE_METERS) return@mapNotNull null
            val start = matched.minProgress
            val end = matched.maxProgress
            if (!start.isFinite() || !end.isFinite()) return@mapNotNull null
            val minLength = maxOf(
                SIGN_MIN_LENGTH_METERS,
                matched.wayLengthMeters * SIGN_MIN_MATCHED_FRACTION,
            )
            if (end - start < minLength) return@mapNotNull null
            Candidate(start, end, limit)
        }.sortedBy { it.start }
        if (candidates.isEmpty()) return emptyList()
        val allBreakpoints = ArrayList<Double>(candidates.size * 2)
        for (candidate in candidates) {
            allBreakpoints.add(candidate.start)
            allBreakpoints.add(candidate.end)
        }
        allBreakpoints.sort()
        val breakpoints = ArrayList<Double>(allBreakpoints.size)
        for (point in allBreakpoints) {
            if (breakpoints.isEmpty() || point - breakpoints.last() > SIGN_BREAK_EPSILON_METERS) {
                breakpoints.add(point)
            }
        }
        val signs = ArrayList<SpeedLimitSign>()
        var lastLimit: Int? = null
        for (index in 0 until breakpoints.size - 1) {
            val start = breakpoints[index]
            val end = breakpoints[index + 1]
            if (end - start < SIGN_BREAK_EPSILON_METERS) continue
            val mid = (start + end) / 2.0
            val winner = candidates
                .filter { it.start <= mid && mid <= it.end }
                .minByOrNull { abs(it.center - mid) } ?: continue
            if (winner.limit == lastLimit) continue
            lastLimit = winner.limit
            signs.add(SpeedLimitSign(routeProgressMeters = start, speedLimitKmh = winner.limit))
            if (signs.size >= MAX_SPEED_LIMIT_SIGNS) break
        }
        return signs
    }

    private data class MatchedWay(
        val way: OsmWay,
        val minProgress: Double,
        val maxProgress: Double,
        val wayLengthMeters: Double = 0.0,
        val maxNodeDistanceMeters: Double = 0.0,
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

    private fun turnLanesRawFor(way: OsmWay, forwardAlongRoute: Boolean): String? {
        val tags = way.tags
        return if (forwardAlongRoute) {
            tags["turn:lanes:forward"] ?: tags["turn:lanes"]
        } else {
            tags["turn:lanes:backward"] ?: tags["turn:lanes"]
        }
    }

    /** Traduce `turn:lanes` de OSM a carriles con flechas y carril recomendado. */
    fun parseLaneGuide(raw: String?, maneuverType: Int): LaneGuide? {
        val lanes = parseLaneInfos(raw)
        if (lanes.none { it.arrows.isNotEmpty() }) return null
        val recommended = recommendedLaneIndex(lanes, maneuverType)
        if (lanes.size <= MAX_VISUAL_LANES) {
            return LaneGuide(lanes = lanes, recommendedIndex = recommended)
        }
        val anchor = recommended ?: (lanes.size - 1) / 2
        val start = (anchor - MAX_VISUAL_LANES / 2)
            .coerceIn(0, lanes.size - MAX_VISUAL_LANES)
        return LaneGuide(
            lanes = lanes.subList(start, start + MAX_VISUAL_LANES).toList(),
            recommendedIndex = recommended?.minus(start),
        )
    }

    /** Traduce `turn:lanes` de OSM a una pista breve en español. */
    fun parseTurnLanes(raw: String?): String? =
        parseLaneInfos(raw)
            .asSequence()
            .map { lane -> lane.arrows.map(::turnLabel).distinct().joinToString(" y ") }
            .filter { it.isNotEmpty() }
            .take(MAX_HINT_LANES)
            .joinToString(" | ")
            .takeIf { it.isNotEmpty() }

    private fun parseLaneInfos(raw: String?): List<LaneInfo> {
        val text = raw?.trim() ?: return emptyList()
        if (text.isEmpty()) return emptyList()
        val lanes = ArrayList<LaneInfo>()
        for (laneRaw in text.split('|')) {
            if (lanes.size >= MAX_PARSED_LANES) break
            val arrows = ArrayList<LaneDirection>()
            for (tokenRaw in laneRaw.split(';')) {
                val direction = LANE_DIRECTIONS[tokenRaw.trim().lowercase(Locale.ROOT)]
                    ?: continue
                if (direction !in arrows) arrows.add(direction)
            }
            lanes.add(LaneInfo(arrows))
        }
        while (lanes.size > 1 && lanes.last().arrows.isEmpty()) lanes.removeAt(lanes.lastIndex)
        return lanes
    }

    private fun turnLabel(direction: LaneDirection): String = when (direction) {
        LaneDirection.LEFT,
        LaneDirection.SLIGHT_LEFT,
        LaneDirection.SHARP_LEFT,
        LaneDirection.MERGE_LEFT -> "izquierda"
        LaneDirection.THROUGH -> "recto"
        LaneDirection.RIGHT,
        LaneDirection.SLIGHT_RIGHT,
        LaneDirection.SHARP_RIGHT,
        LaneDirection.MERGE_RIGHT -> "derecha"
        LaneDirection.UTURN -> "cambio de sentido"
    }

    private const val MAX_VISUAL_LANES = 8
    private const val MAX_PARSED_LANES = 32
    private const val MAX_HINT_LANES = 4

    private val LANE_DIRECTIONS = mapOf(
        "left" to LaneDirection.LEFT,
        "slight_left" to LaneDirection.SLIGHT_LEFT,
        "sharp_left" to LaneDirection.SHARP_LEFT,
        "merge_to_left" to LaneDirection.MERGE_LEFT,
        "through" to LaneDirection.THROUGH,
        "slight_right" to LaneDirection.SLIGHT_RIGHT,
        "sharp_right" to LaneDirection.SHARP_RIGHT,
        "right" to LaneDirection.RIGHT,
        "merge_to_right" to LaneDirection.MERGE_RIGHT,
        "reverse" to LaneDirection.UTURN,
        "uturn" to LaneDirection.UTURN,
    )

    private enum class LaneNeed {
        LEFT,
        SLIGHT_LEFT,
        SHARP_LEFT,
        THROUGH,
        SLIGHT_RIGHT,
        SHARP_RIGHT,
        RIGHT,
        UTURN,
    }

    private val LEFT_LANE_ARROWS = setOf(
        LaneDirection.LEFT,
        LaneDirection.SLIGHT_LEFT,
        LaneDirection.SHARP_LEFT,
    )
    private val RIGHT_LANE_ARROWS = setOf(
        LaneDirection.RIGHT,
        LaneDirection.SLIGHT_RIGHT,
        LaneDirection.SHARP_RIGHT,
    )

    private fun recommendedLaneIndex(lanes: List<LaneInfo>, maneuverType: Int): Int? {
        val need = when (maneuverType) {
            10 -> LaneNeed.RIGHT
            11 -> LaneNeed.SHARP_RIGHT
            9, 18, 20, 23, 42 -> LaneNeed.SLIGHT_RIGHT
            14 -> LaneNeed.SHARP_LEFT
            15 -> LaneNeed.LEFT
            16, 19, 21, 24, 43 -> LaneNeed.SLIGHT_LEFT
            12, 13 -> LaneNeed.UTURN
            7, 8, 17, 22, 25 -> LaneNeed.THROUGH
            else -> return null
        }
        val scored = lanes.mapIndexedNotNull { index, lane ->
            val score = laneMatchScore(lane.arrows, need)
            if (score > 0) index to score else null
        }
        val maxScore = scored.maxOfOrNull { it.second } ?: return null
        val candidates = scored.filter { it.second == maxScore }.map { it.first }
        return when (need) {
            LaneNeed.LEFT, LaneNeed.SLIGHT_LEFT, LaneNeed.SHARP_LEFT, LaneNeed.UTURN -> candidates.min()
            LaneNeed.RIGHT, LaneNeed.SLIGHT_RIGHT, LaneNeed.SHARP_RIGHT -> candidates.max()
            LaneNeed.THROUGH -> candidates.minBy { abs(it - lanes.lastIndex / 2.0) }
        }
    }

    private fun laneMatchScore(arrows: List<LaneDirection>, need: LaneNeed): Int {
        if (arrows.isEmpty()) return -1
        val exact = when (need) {
            LaneNeed.LEFT -> LaneDirection.LEFT
            LaneNeed.SLIGHT_LEFT -> LaneDirection.SLIGHT_LEFT
            LaneNeed.SHARP_LEFT -> LaneDirection.SHARP_LEFT
            LaneNeed.THROUGH -> LaneDirection.THROUGH
            LaneNeed.SLIGHT_RIGHT -> LaneDirection.SLIGHT_RIGHT
            LaneNeed.SHARP_RIGHT -> LaneDirection.SHARP_RIGHT
            LaneNeed.RIGHT -> LaneDirection.RIGHT
            LaneNeed.UTURN -> LaneDirection.UTURN
        }
        val group = when (need) {
            LaneNeed.LEFT, LaneNeed.SLIGHT_LEFT, LaneNeed.SHARP_LEFT -> LEFT_LANE_ARROWS
            LaneNeed.RIGHT, LaneNeed.SLIGHT_RIGHT, LaneNeed.SHARP_RIGHT -> RIGHT_LANE_ARROWS
            LaneNeed.THROUGH -> setOf(LaneDirection.THROUGH)
            LaneNeed.UTURN -> setOf(LaneDirection.UTURN)
        }
        if (arrows.none { it in group }) return -1
        var score = 1
        if (exact in arrows) score += 2
        if (LaneDirection.THROUGH !in arrows) score += 1
        if (arrows.size == 1) score += 1
        return score
    }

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
