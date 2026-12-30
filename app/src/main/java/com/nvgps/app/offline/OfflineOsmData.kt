package com.nvgps.app.offline

import com.nvgps.app.navigation.LatLng
import com.nvgps.app.navigation.OsmRoadData
import com.nvgps.app.navigation.OsmRoadResponse
import com.nvgps.app.navigation.OsmWay
import com.nvgps.app.navigation.SpeedCamera
import java.math.BigDecimal
import java.util.Base64
import kotlin.math.roundToLong

/**
 * Límite de velocidad OSM guardado para una vía de una zona descargada.
 * [forwardLimitKmh] y [backwardLimitKmh] ya resuelven `maxspeed:forward`,
 * `maxspeed:backward` y `maxspeed` según el sentido de la vía.
 */
data class OfflineSpeedWay(
    val id: Long,
    val nodes: List<LatLng>,
    val forwardLimitKmh: Int? = null,
    val backwardLimitKmh: Int? = null,
)

/** Límites de velocidad y radares OSM guardados de una zona o de varias zonas juntas. */
data class OfflineOsmData(
    val ways: List<OfflineSpeedWay> = emptyList(),
    val cameras: List<SpeedCamera> = emptyList(),
) {
    val isEmpty: Boolean
        get() = ways.isEmpty() && cameras.isEmpty()

    /** Convierte los datos guardados al mismo formato que la respuesta de Overpass. */
    fun toOsmRoadResponse(): OsmRoadResponse {
        val osmWays = ArrayList<OsmWay>(ways.size)
        for (way in ways) {
            if (way.nodes.size < 2) continue
            val tags = HashMap<String, String>(3)
            way.forwardLimitKmh?.let { tags["maxspeed:forward"] = it.toString() }
            way.backwardLimitKmh?.let { tags["maxspeed:backward"] = it.toString() }
            if (tags.isEmpty()) continue
            tags["highway"] = "road"
            osmWays.add(OsmWay(id = way.id, tags = tags, nodes = way.nodes))
        }
        return OsmRoadResponse(ways = osmWays, cameras = cameras)
    }

    companion object {
        private const val MAX_WAYS = 80_000
        private const val MAX_CAMERAS = 20_000

        /** Filtra una respuesta OSM y deja solo lo necesario para los avisos de velocidad. */
        fun fromOsmResponse(response: OsmRoadResponse): OfflineOsmData {
            val ways = ArrayList<OfflineSpeedWay>()
            for (way in response.ways) {
                if (ways.size >= MAX_WAYS) break
                if (way.id <= 0L || way.nodes.size < 2) continue
                val forward = OsmRoadData.parseSpeedLimitKmh(
                    way.tags["maxspeed:forward"] ?: way.tags["maxspeed"],
                )
                val backward = OsmRoadData.parseSpeedLimitKmh(
                    way.tags["maxspeed:backward"] ?: way.tags["maxspeed"],
                )
                if (forward == null && backward == null) continue
                ways.add(
                    OfflineSpeedWay(
                        id = way.id,
                        nodes = way.nodes,
                        forwardLimitKmh = forward,
                        backwardLimitKmh = backward,
                    ),
                )
            }
            val cameras = response.cameras
                .asSequence()
                .filter {
                    it.id > 0L && it.latitude.isFinite() && it.longitude.isFinite() &&
                        it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
                }
                .distinctBy { it.id }
                .take(MAX_CAMERAS)
                .map { it.copy(routeProgressMeters = 0.0) }
                .toList()
            return OfflineOsmData(ways = ways, cameras = cameras)
        }

        /** Une los datos de varias zonas sin repetir vías ni radares. */
        fun merge(parts: Iterable<OfflineOsmData>): OfflineOsmData {
            val ways = LinkedHashMap<Long, OfflineSpeedWay>()
            val cameras = LinkedHashMap<Long, SpeedCamera>()
            for (part in parts) {
                for (way in part.ways) {
                    if (way.id !in ways) ways[way.id] = way
                }
                for (camera in part.cameras) {
                    if (camera.id !in cameras) cameras[camera.id] = camera
                }
            }
            return OfflineOsmData(ways = ways.values.toList(), cameras = cameras.values.toList())
        }

        /** Zonas descargadas que contienen algún punto de la ruta. */
        fun zonesForGeometry(
            zones: List<OfflineZone>,
            geometry: List<LatLng>,
        ): List<OfflineZone> {
            if (zones.isEmpty() || geometry.isEmpty()) return emptyList()
            return zones.filter { zone ->
                geometry.any { point -> zone.contains(point.latitude, point.longitude) }
            }
        }
    }
}

/**
 * Códec de texto compacto para los límites de velocidad y radares de una zona.
 * No usa JSON ni APIs de Android para poder probarlo en JVM.
 */
object OfflineOsmCodec {
    private const val HEADER = "NoriqOfflineOsm/1"
    private const val NONE = "-"

    fun encode(data: OfflineOsmData): String {
        val builder = StringBuilder()
        builder.append(HEADER).append('\n')
        for (way in data.ways) {
            if (way.id <= 0L || way.nodes.size < 2) continue
            builder.append('W').append('\t')
                .append(way.id).append('\t')
            way.nodes.forEachIndexed { index, node ->
                if (index > 0) builder.append(';')
                builder.append(formatCoord(node.latitude))
                    .append(',')
                    .append(formatCoord(node.longitude))
            }
            builder.append('\t').append(way.forwardLimitKmh?.toString() ?: NONE)
            builder.append('\t').append(way.backwardLimitKmh?.toString() ?: NONE)
            builder.append('\n')
        }
        for (camera in data.cameras) {
            if (camera.id <= 0L) continue
            val name = camera.name
                ?.takeIf { it.isNotBlank() }
                ?.let { Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8)) }
                ?: NONE
            builder.append('C').append('\t')
                .append(camera.id).append('\t')
                .append(formatCoord(camera.latitude)).append('\t')
                .append(formatCoord(camera.longitude)).append('\t')
                .append(camera.speedLimitKmh?.toString() ?: NONE).append('\t')
                .append(name).append('\n')
        }
        return builder.toString()
    }

    fun decode(text: String): OfflineOsmData? {
        val lines = text.lineSequence().iterator()
        if (!lines.hasNext()) return null
        if (lines.next().trim() != HEADER) return null
        val ways = ArrayList<OfflineSpeedWay>()
        val cameras = ArrayList<SpeedCamera>()
        while (lines.hasNext()) {
            val line = lines.next()
            if (line.isBlank()) continue
            val parts = line.split('\t')
            when (parts.firstOrNull()) {
                "W" -> parseWay(parts)?.let { way ->
                    if (ways.size < MAX_WAYS) ways.add(way)
                }
                "C" -> parseCamera(parts)?.let { camera ->
                    if (cameras.size < MAX_CAMERAS) cameras.add(camera)
                }
            }
        }
        return OfflineOsmData(ways = ways, cameras = cameras)
    }

    private fun parseWay(parts: List<String>): OfflineSpeedWay? {
        if (parts.size < 5) return null
        val id = parts[1].toLongOrNull() ?: return null
        if (id <= 0L) return null
        val nodes = ArrayList<LatLng>()
        for (token in parts[2].split(';')) {
            val coords = token.split(',')
            if (coords.size != 2) continue
            val latitude = coords[0].toDoubleOrNull() ?: continue
            val longitude = coords[1].toDoubleOrNull() ?: continue
            if (!latitude.isFinite() || !longitude.isFinite()) continue
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) continue
            nodes.add(LatLng(latitude, longitude))
        }
        if (nodes.size < 2) return null
        val forward = parseLimit(parts[3])
        val backward = parseLimit(parts[4])
        if (forward == null && backward == null) return null
        return OfflineSpeedWay(
            id = id,
            nodes = nodes,
            forwardLimitKmh = forward,
            backwardLimitKmh = backward,
        )
    }

    private fun parseCamera(parts: List<String>): SpeedCamera? {
        if (parts.size < 6) return null
        val id = parts[1].toLongOrNull() ?: return null
        if (id <= 0L) return null
        val latitude = parts[2].toDoubleOrNull() ?: return null
        val longitude = parts[3].toDoubleOrNull() ?: return null
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val limit = parseLimit(parts[4])
        val name = if (parts[5] == NONE || parts[5].isEmpty()) {
            null
        } else {
            runCatching {
                String(Base64.getDecoder().decode(parts[5]), Charsets.UTF_8)
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }.getOrNull()
        }
        return SpeedCamera(
            id = id,
            latitude = latitude,
            longitude = longitude,
            name = name,
            speedLimitKmh = limit,
        )
    }

    private fun parseLimit(raw: String): Int? {
        if (raw == NONE || raw.isEmpty()) return null
        val value = raw.toIntOrNull() ?: return null
        return value.takeIf { it in 1..300 }
    }

    private fun formatCoord(value: Double): String {
        if (!value.isFinite()) return "0"
        val scaled = (value * 1_000_000.0).roundToLong()
        return BigDecimal.valueOf(scaled, 6).stripTrailingZeros().toPlainString()
    }

    private const val MAX_WAYS = 80_000
    private const val MAX_CAMERAS = 20_000
}
