package com.nvgps.app.offline

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

/** Tipo de zona descargable: circular o un lugar administrativo (país, región o ciudad). */
enum class OfflineAreaKind(val maxVectorZoom: Int, val maxDemZoom: Int) {
    CIRCLE(14, 12),
    CITY(14, 12),
    REGION(12, 10),
    COUNTRY(10, 8),
}

data class OfflineCoord(val longitude: Double, val latitude: Double)

data class OfflineBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
) {
    val centerLat: Double get() = (south + north) / 2.0
    val centerLon: Double get() = (west + east) / 2.0
}

/** Área solicitada para una descarga (aún no descargada). */
data class OfflineArea(
    val kind: OfflineAreaKind = OfflineAreaKind.CIRCLE,
    val name: String = "",
    val centerLat: Double,
    val centerLon: Double,
    val radiusKm: Double,
    val bounds: OfflineBounds? = null,
    val rings: List<List<OfflineCoord>> = emptyList(),
) {
    val hasPolygon: Boolean
        get() = bounds != null && rings.any { it.size >= 3 }

    val isValid: Boolean
        get() = if (hasPolygon) {
            val box = bounds
            box != null &&
                centerLat.isFinite() && centerLon.isFinite() &&
                box.south.isFinite() && box.north.isFinite() &&
                box.west.isFinite() && box.east.isFinite() &&
                box.north > box.south
        } else {
            centerLat.isFinite() && centerLon.isFinite() &&
                radiusKm.isFinite() && radiusKm > 0.0
        }
}

data class OfflineZone(
    val id: String,
    val name: String,
    val centerLat: Double,
    val centerLon: Double,
    val radiusKm: Double,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val sizeBytes: Long,
    val tileCount: Int,
    val tiles: List<String>,
    val placeCount: Int = 0,
    val kind: OfflineAreaKind = OfflineAreaKind.CIRCLE,
    val bounds: OfflineBounds? = null,
    val rings: List<List<OfflineCoord>> = emptyList(),
    /** Segmentos de ruteo BRouter guardados para esta zona. */
    val routingSegments: List<String> = emptyList(),
) {
    val hasPolygon: Boolean
        get() = bounds != null && rings.any { it.size >= 3 }

    /** Máximo zoom con mapa vectorial descargado para esta zona. */
    val detailMaxVectorZoom: Int
        get() = kind.maxVectorZoom

    /** Máximo zoom con relieve descargado para esta zona. */
    val detailMaxDemZoom: Int
        get() = kind.maxDemZoom

    fun contains(latitude: Double, longitude: Double): Boolean {
        if (hasPolygon) return rings.any { ringContains(latitude, longitude, it) }
        return haversineKm(latitude, longitude, centerLat, centerLon) <= radiusKm
    }

    /** Mismo contorno que la zona, para consultar o descargar datos OSM. */
    fun toArea(): OfflineArea = OfflineArea(
        kind = kind,
        name = name,
        centerLat = centerLat,
        centerLon = centerLon,
        radiusKm = radiusKm,
        bounds = bounds,
        rings = rings,
    )

    /** Distancia en km hasta el borde de la zona (0 si está dentro). */
    fun distanceToEdgeKm(latitude: Double, longitude: Double): Double {
        if (!hasPolygon) {
            return (haversineKm(latitude, longitude, centerLat, centerLon) - radiusKm)
                .coerceAtLeast(0.0)
        }
        var best = Double.MAX_VALUE
        for (ring in rings) {
            if (ring.size < 2) continue
            for (index in ring.indices) {
                val a = ring[index]
                val b = ring[(index + 1) % ring.size]
                val distance = distanceToSegmentKm(latitude, longitude, a, b)
                if (distance < best) best = distance
            }
        }
        return if (best == Double.MAX_VALUE) 0.0 else best
    }
}

enum class OfflineTileLayer(val folder: String, val extension: String) {
    VECTOR("vector", "pbf"),
    DEM("dem", "webp"),
    NE2("ne2", "png"),
}

data class PlannedTile(
    val layer: OfflineTileLayer,
    val z: Int,
    val x: Int,
    val y: Int,
) {
    val relativePath: String
        get() = "tiles/${layer.folder}/$z/$x/$y.${layer.extension}"
}

data class OfflinePlan(
    val centerLat: Double,
    val centerLon: Double,
    val radiusKm: Double,
    val tiles: List<PlannedTile>,
    val estimatedBytes: Long,
    val kind: OfflineAreaKind = OfflineAreaKind.CIRCLE,
    val name: String = "",
    val bounds: OfflineBounds? = null,
    val rings: List<List<OfflineCoord>> = emptyList(),
) {
    val tileCount: Int
        get() = tiles.size

    val maxVectorZoom: Int
        get() = kind.maxVectorZoom
}

/**
 * Calcula qué teselas hacen falta para una zona:
 * - Mapa vectorial OpenFreeMap/OpenMapTiles: z0..14 en círculos y ciudades,
 *   hasta z12 en regiones y hasta z10 en países (MapLibre lo amplía después).
 * - Relieve Copernicus de Mapterhorn: z0..12 (z10 en regiones, z8 en países).
 * - Fondo Natural Earth del estilo: z0..6.
 */
object OfflinePlanner {
    const val VECTOR_MIN_ZOOM = 0
    const val VECTOR_MAX_ZOOM = 14
    const val DEM_MIN_ZOOM = 0
    const val DEM_MAX_ZOOM = 12
    const val NE2_MIN_ZOOM = 0
    const val NE2_MAX_ZOOM = 6

    val RADIUS_OPTIONS_KM = listOf(2.0, 5.0, 10.0)
    val GLYPH_RANGES = listOf(
        "0-255",
        "256-511",
        "512-767",
        "768-1023",
        "1024-1279",
        "8192-8447",
        "8448-8703",
    )

    private const val ESTIMATE_COMMON_BYTES = 2_400_000L
    private const val ROUTING_SEGMENT_AVG_BYTES = 140_000_000L
    private const val VECTOR_DEFAULT_AVG_BYTES = 150_000L
    private const val DEM_AVG_BYTES = 135_000L
    private const val NE2_AVG_BYTES = 180_000L

    private val VECTOR_AVG_BYTES = mapOf(
        0 to 85_000L,
        1 to 210_000L,
        2 to 1_300_000L,
        3 to 1_120_000L,
        4 to 390_000L,
        5 to 270_000L,
        6 to 245_000L,
        7 to 190_000L,
        8 to 125_000L,
        9 to 140_000L,
        10 to 80_000L,
        11 to 70_000L,
        12 to 90_000L,
        13 to 150_000L,
        14 to 450_000L,
    )

    fun plan(centerLat: Double, centerLon: Double, radiusKm: Double): OfflinePlan = plan(
        OfflineArea(
            kind = OfflineAreaKind.CIRCLE,
            centerLat = centerLat,
            centerLon = centerLon,
            radiusKm = radiusKm,
        ),
    )

    /** Recuadro geográfico de una zona; sirve para consultar datos OSM de la zona. */
    fun boundsFor(area: OfflineArea): OfflineBounds? {
        if (area.hasPolygon) return area.bounds
        if (!area.isValid) return null
        val latDelta = area.radiusKm / 111.32
        val cosLat = cos(Math.toRadians(area.centerLat)).coerceAtLeast(0.1)
        val lonDelta = area.radiusKm / (111.32 * cosLat)
        return OfflineBounds(
            south = (area.centerLat - latDelta).coerceAtLeast(-85.0),
            west = (area.centerLon - lonDelta).coerceAtLeast(-180.0),
            north = (area.centerLat + latDelta).coerceAtMost(85.0),
            east = (area.centerLon + lonDelta).coerceAtMost(180.0),
        )
    }

    fun plan(area: OfflineArea): OfflinePlan {
        val tiles = ArrayList<PlannedTile>()
        val maxVector = area.kind.maxVectorZoom
        val maxDem = area.kind.maxDemZoom
        val bounds = area.bounds
        if (area.hasPolygon && bounds != null) {
            for (z in VECTOR_MIN_ZOOM..maxVector) {
                tilesForPolygon(area.rings, bounds, z).forEach { (x, y) ->
                    tiles.add(PlannedTile(OfflineTileLayer.VECTOR, z, x, y))
                }
            }
            for (z in DEM_MIN_ZOOM..maxDem) {
                tilesForPolygon(area.rings, bounds, z).forEach { (x, y) ->
                    tiles.add(PlannedTile(OfflineTileLayer.DEM, z, x, y))
                }
            }
            for (z in NE2_MIN_ZOOM..NE2_MAX_ZOOM) {
                tilesForPolygon(area.rings, bounds, z).forEach { (x, y) ->
                    tiles.add(PlannedTile(OfflineTileLayer.NE2, z, x, y))
                }
            }
        } else {
            for (z in VECTOR_MIN_ZOOM..maxVector) {
                tilesForCircle(area.centerLat, area.centerLon, area.radiusKm, z).forEach { (x, y) ->
                    tiles.add(PlannedTile(OfflineTileLayer.VECTOR, z, x, y))
                }
            }
            for (z in DEM_MIN_ZOOM..maxDem) {
                tilesForCircle(area.centerLat, area.centerLon, area.radiusKm, z).forEach { (x, y) ->
                    tiles.add(PlannedTile(OfflineTileLayer.DEM, z, x, y))
                }
            }
            for (z in NE2_MIN_ZOOM..NE2_MAX_ZOOM) {
                tilesForCircle(area.centerLat, area.centerLon, area.radiusKm, z).forEach { (x, y) ->
                    tiles.add(PlannedTile(OfflineTileLayer.NE2, z, x, y))
                }
            }
        }

        var estimatedBytes = ESTIMATE_COMMON_BYTES
        for (tile in tiles) {
            estimatedBytes += when (tile.layer) {
                OfflineTileLayer.VECTOR -> VECTOR_AVG_BYTES[tile.z] ?: VECTOR_DEFAULT_AVG_BYTES
                OfflineTileLayer.DEM -> DEM_AVG_BYTES
                OfflineTileLayer.NE2 -> NE2_AVG_BYTES
            }
        }
        estimatedBytes += OfflineRouting.segmentNames(area).size * ROUTING_SEGMENT_AVG_BYTES
        return OfflinePlan(
            centerLat = area.centerLat,
            centerLon = area.centerLon,
            radiusKm = area.radiusKm,
            tiles = tiles,
            estimatedBytes = estimatedBytes,
            kind = area.kind,
            name = area.name,
            bounds = bounds,
            rings = area.rings,
        )
    }

    internal fun tilesForCircle(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        z: Int,
    ): List<Pair<Int, Int>> {
        val n = 1 shl z
        val latDelta = radiusKm / 111.32
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.1)
        val lonDelta = radiusKm / (111.32 * cosLat)
        val north = (centerLat + latDelta).coerceAtMost(85.0511)
        val south = (centerLat - latDelta).coerceAtLeast(-85.0511)
        val west = (centerLon - lonDelta).coerceAtLeast(-180.0)
        val east = (centerLon + lonDelta).coerceAtMost(180.0)

        val xMin = lonToTileX(west, z).coerceIn(0, n - 1)
        val xMax = lonToTileX(east, z).coerceIn(0, n - 1)
        val yMin = latToTileY(north, z).coerceIn(0, n - 1)
        val yMax = latToTileY(south, z).coerceIn(0, n - 1)

        val result = ArrayList<Pair<Int, Int>>()
        for (x in xMin..xMax) {
            for (y in yMin..yMax) {
                if (tileIntersectsCircle(centerLat, centerLon, radiusKm, z, x, y)) {
                    result.add(x to y)
                }
            }
        }
        return result
    }

    /**
     * Teselas de una cuadrícula de zoom que tocan un polígono (uno o varios anillos
     * exteriores, con coordenadas en grados). Rellena el interior con líneas de
     * barrido y marca las teselas del contorno recorriendo cada arista.
     */
    internal fun tilesForPolygon(
        rings: List<List<OfflineCoord>>,
        bounds: OfflineBounds,
        z: Int,
    ): List<Pair<Int, Int>> {
        val n = 1 shl z
        val validRings = rings.filter { it.size >= 3 }
        if (validRings.isEmpty()) return emptyList()
        val result = HashSet<Long>()
        val south = bounds.south.coerceIn(-85.0, 85.0)
        val north = bounds.north.coerceIn(-85.0, 85.0)
        val yMin = latToTileY(north, z).coerceIn(0, n - 1)
        val yMax = latToTileY(south, z).coerceIn(0, n - 1)

        for (y in yMin..yMax) {
            val latTop = tileNorthLat(z, y, n)
            val latBottom = tileNorthLat(z, y + 1, n)
            val latMid = (latTop + latBottom) / 2.0
            val crossings = ArrayList<Double>()
            for (ring in validRings) {
                for (index in ring.indices) {
                    val a = ring[index]
                    val b = ring[(index + 1) % ring.size]
                    if ((a.latitude > latMid) == (b.latitude > latMid)) continue
                    val t = (latMid - a.latitude) / (b.latitude - a.latitude)
                    crossings.add(a.longitude + t * longitudeDelta(a.longitude, b.longitude))
                }
            }
            if (crossings.isEmpty()) continue
            crossings.sort()
            var index = 0
            while (index + 1 < crossings.size) {
                addLonInterval(crossings[index], crossings[index + 1], y, z, n, result)
                index += 2
            }
        }

        for (ring in validRings) {
            for (index in ring.indices) {
                markEdgeTiles(ring[index], ring[(index + 1) % ring.size], z, n, result)
            }
        }

        val list = result.map { key ->
            val y = (key / n).toInt()
            val x = (key % n).toInt()
            x to y
        }
        return list.sortedWith(compareBy({ it.second }, { it.first }))
    }

    private fun addLonInterval(
        lonA: Double,
        lonB: Double,
        y: Int,
        z: Int,
        n: Int,
        out: MutableSet<Long>,
    ) {
        val span = lonB - lonA
        if (span < 0.0) return
        if (span >= 360.0) {
            for (x in 0 until n) out.add(y.toLong() * n + x)
            return
        }
        val start = floor((lonA + 180.0) / 360.0 * n).toInt()
        val end = floor((lonB + 180.0) / 360.0 * n).toInt()
        for (rawX in start..end) {
            val x = ((rawX % n) + n) % n
            out.add(y.toLong() * n + x)
        }
    }

    private fun markEdgeTiles(
        a: OfflineCoord,
        b: OfflineCoord,
        z: Int,
        n: Int,
        out: MutableSet<Long>,
    ) {
        val x1 = lonToTileXf(a.longitude, z)
        val y1 = latToTileYf(a.latitude.coerceIn(-85.0, 85.0), z)
        val lonB = a.longitude + longitudeDelta(a.longitude, b.longitude)
        val x2 = lonToTileXf(lonB, z)
        val y2 = latToTileYf(b.latitude.coerceIn(-85.0, 85.0), z)
        val dx = x2 - x1
        val dy = y2 - y1
        val steps = ceil(abs(dx) + abs(dy)).toInt().coerceIn(0, 60_000)
        fun addAt(t: Double) {
            val x = floor(x1 + dx * t).toInt()
            val y = floor(y1 + dy * t).toInt()
            if (y !in 0 until n) return
            val wrapped = ((x % n) + n) % n
            out.add(y.toLong() * n + wrapped)
        }
        if (steps == 0) {
            addAt(0.0)
            return
        }
        for (step in 0..steps) {
            addAt(step.toDouble() / steps)
        }
    }

    private fun tileNorthLat(z: Int, y: Int, n: Int): Double = Math.toDegrees(
        atan(sinh(PI * (1.0 - 2.0 * y / n))),
    )

    private fun lonToTileX(lon: Double, z: Int): Int {
        val n = 1 shl z
        return floor((lon + 180.0) / 360.0 * n).toInt()
    }

    private fun lonToTileXf(lon: Double, z: Int): Double {
        val n = (1 shl z).toDouble()
        return (lon + 180.0) / 360.0 * n
    }

    private fun latToTileY(lat: Double, z: Int): Int {
        val n = 1 shl z
        val rad = Math.toRadians(lat)
        return floor((1.0 - asinh(tan(rad)) / PI) / 2.0 * n).toInt()
    }

    private fun latToTileYf(lat: Double, z: Int): Double {
        val n = (1 shl z).toDouble()
        val rad = Math.toRadians(lat)
        return (1.0 - asinh(tan(rad)) / PI) / 2.0 * n
    }

    private fun tileIntersectsCircle(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        z: Int,
        x: Int,
        y: Int,
    ): Boolean {
        val n = 1 shl z
        val lonWest = x.toDouble() / n * 360.0 - 180.0
        val lonEast = (x + 1).toDouble() / n * 360.0 - 180.0
        val latNorth = Math.toDegrees(
            atan(sinh(PI * (1.0 - 2.0 * y / n))),
        )
        val latSouth = Math.toDegrees(
            atan(sinh(PI * (1.0 - 2.0 * (y + 1) / n))),
        )

        val nearestLat = centerLat.coerceIn(latSouth, latNorth)
        val deltaLatKm = abs(centerLat - nearestLat) * 111.32
        val deltaLonDeg = when {
            centerLon < lonWest -> lonWest - centerLon
            centerLon > lonEast -> centerLon - lonEast
            else -> 0.0
        }
        val deltaLonKm = deltaLonDeg * 111.32 * cos(Math.toRadians(centerLat))
        return hypot(deltaLatKm, deltaLonKm) <= radiusKm
    }
}

/** Diferencia de longitud por el camino más corto (gestiona el antimeridiano). */
private fun longitudeDelta(lonA: Double, lonB: Double): Double {
    var delta = lonB - lonA
    while (delta > 180.0) delta -= 360.0
    while (delta < -180.0) delta += 360.0
    return delta
}

internal fun ringContains(latitude: Double, longitude: Double, ring: List<OfflineCoord>): Boolean {
    if (ring.size < 3) return false
    var inside = false
    for (index in ring.indices) {
        val a = ring[index]
        val b = ring[(index + 1) % ring.size]
        if ((a.latitude > latitude) == (b.latitude > latitude)) continue
        val t = (latitude - a.latitude) / (b.latitude - a.latitude)
        val lonB = a.longitude + longitudeDelta(a.longitude, b.longitude)
        var crossLon = a.longitude + t * (lonB - a.longitude)
        while (crossLon - longitude > 180.0) crossLon -= 360.0
        while (crossLon - longitude < -180.0) crossLon += 360.0
        if (crossLon > longitude) inside = !inside
    }
    return inside
}

private fun distanceToSegmentKm(
    latitude: Double,
    longitude: Double,
    a: OfflineCoord,
    b: OfflineCoord,
): Double {
    val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
    val ax = longitudeDelta(longitude, a.longitude) * 111.32 * cosLat
    val ay = (a.latitude - latitude) * 111.32
    val bx = longitudeDelta(longitude, b.longitude) * 111.32 * cosLat
    val by = (b.latitude - latitude) * 111.32
    val dx = bx - ax
    val dy = by - ay
    val lengthSq = dx * dx + dy * dy
    val t = if (lengthSq <= 0.0) {
        0.0
    } else {
        ((-ax * dx) + (-ay * dy)) / lengthSq
    }.coerceIn(0.0, 1.0)
    return hypot(ax + t * dx, ay + t * dy)
}

/**
 * Devuelve un punto dentro del polígono, lo más cerca posible del centro del
 * recuadro. Sirve para centrar el mapa dentro de la zona al mostrarla.
 */
fun interiorPointFor(rings: List<List<OfflineCoord>>, bounds: OfflineBounds): OfflineCoord {
    val validRings = rings.filter { it.size >= 3 }
    val boxLat = bounds.centerLat
    val boxLon = bounds.centerLon
    if (validRings.isEmpty()) return OfflineCoord(boxLon, boxLat)
    fun inside(lat: Double, lon: Double): Boolean =
        validRings.any { ringContains(lat, lon, it) }
    if (inside(boxLat, boxLon)) return OfflineCoord(boxLon, boxLat)

    var reference: OfflineCoord? = null
    val sortedRings = validRings.sortedByDescending { abs(ringSignedArea(it)) }
    for (ring in sortedRings) {
        val centroid = ringCentroid(ring) ?: continue
        if (inside(centroid.latitude, centroid.longitude)) {
            reference = centroid
            break
        }
    }
    if (reference == null) {
        val steps = 24
        var best: OfflineCoord? = null
        var bestDistance = Double.MAX_VALUE
        for (ix in 0..steps) {
            val lon = bounds.west + (bounds.east - bounds.west) * ix / steps
            for (iy in 0..steps) {
                val lat = bounds.south + (bounds.north - bounds.south) * iy / steps
                if (!inside(lat, lon)) continue
                val distance = haversineKm(boxLat, boxLon, lat, lon)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = OfflineCoord(lon, lat)
                }
            }
        }
        return best ?: OfflineCoord(boxLon, boxLat)
    }
    val target = reference
    val nearest = nearestPointOnRings(boxLat, boxLon, validRings)
    if (nearest != null) {
        val deltaLon = longitudeDelta(nearest.longitude, target.longitude)
        for (step in 1..50) {
            val t = step * 0.02
            val lon = normalizeLongitude(nearest.longitude + deltaLon * t)
            val lat = nearest.latitude + (target.latitude - nearest.latitude) * t
            if (inside(lat, lon)) return OfflineCoord(lon, lat)
        }
    }
    return target
}

private fun unwrapRing(ring: List<OfflineCoord>): List<OfflineCoord> {
    if (ring.isEmpty()) return emptyList()
    val result = ArrayList<OfflineCoord>(ring.size)
    var previousLon = ring[0].longitude
    result.add(ring[0])
    for (index in 1 until ring.size) {
        previousLon += longitudeDelta(previousLon, ring[index].longitude)
        result.add(OfflineCoord(previousLon, ring[index].latitude))
    }
    return result
}

private fun ringSignedArea(ring: List<OfflineCoord>): Double {
    val points = unwrapRing(ring)
    if (points.size < 3) return 0.0
    var area = 0.0
    for (index in points.indices) {
        val a = points[index]
        val b = points[(index + 1) % points.size]
        area += a.longitude * b.latitude - b.longitude * a.latitude
    }
    return area / 2.0
}

private fun ringCentroid(ring: List<OfflineCoord>): OfflineCoord? {
    val points = unwrapRing(ring)
    if (points.size < 3) return null
    var area = 0.0
    var cx = 0.0
    var cy = 0.0
    for (index in points.indices) {
        val a = points[index]
        val b = points[(index + 1) % points.size]
        val cross = a.longitude * b.latitude - b.longitude * a.latitude
        area += cross
        cx += (a.longitude + b.longitude) * cross
        cy += (a.latitude + b.latitude) * cross
    }
    if (abs(area) < 1e-12) return null
    return OfflineCoord(normalizeLongitude(cx / (3.0 * area)), cy / (3.0 * area))
}

private fun nearestPointOnRings(
    latitude: Double,
    longitude: Double,
    rings: List<List<OfflineCoord>>,
): OfflineCoord? {
    val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
    var best: OfflineCoord? = null
    var bestDistanceSq = Double.MAX_VALUE
    for (ring in rings) {
        for (index in ring.indices) {
            val a = ring[index]
            val b = ring[(index + 1) % ring.size]
            val ax = longitudeDelta(longitude, a.longitude) * cosLat
            val ay = a.latitude - latitude
            val bx = longitudeDelta(longitude, b.longitude) * cosLat
            val by = b.latitude - latitude
            val dx = bx - ax
            val dy = by - ay
            val lengthSq = dx * dx + dy * dy
            val t = if (lengthSq <= 0.0) {
                0.0
            } else {
                ((-ax * dx) - (ay * dy)) / lengthSq
            }.coerceIn(0.0, 1.0)
            val px = ax + t * dx
            val py = ay + t * dy
            val distanceSq = px * px + py * py
            if (distanceSq < bestDistanceSq) {
                bestDistanceSq = distanceSq
                best = OfflineCoord(
                    normalizeLongitude(longitude + px / cosLat),
                    latitude + py,
                )
            }
        }
    }
    return best
}

private fun normalizeLongitude(longitude: Double): Double {
    var value = longitude
    while (value > 180.0) value -= 360.0
    while (value < -180.0) value += 360.0
    return value
}

fun formatOfflineMegabytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 0.05) {
        String.format(Locale.US, "%.1f", mb).replace('.', ',') + " MB"
    } else {
        String.format(Locale.US, "%.0f", bytes / 1024.0).replace('.', ',') + " KB"
    }
}

/** Formatea una cantidad de almacenamiento: GB si llega a 1 GB y MB/KB si es menor. */
fun formatOfflineStorage(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val gb = safe / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(Locale.US, "%.1f", gb).replace('.', ',') + " GB"
    } else {
        formatOfflineMegabytes(safe)
    }
}

/** Indica si el almacenamiento libre alcanza para la descarga estimada de una zona. */
fun hasEnoughOfflineSpace(estimatedBytes: Long, freeBytes: Long): Boolean =
    freeBytes >= estimatedBytes

/** Descarga o actualización guardada para retomarla si la app se cierra. */
data class OfflinePendingDownload(
    val area: OfflineArea,
    val zoneId: String? = null,
)

data class OfflineZoneGap(
    val zone: OfflineZone,
    val distanceKm: Double,
)

/**
 * Comprueba si un punto queda fuera de todas las zonas descargadas y, si es así,
 * devuelve la zona más cercana junto con la distancia hasta su borde.
 */
fun nearestOfflineZoneOutside(
    latitude: Double,
    longitude: Double,
    zones: List<OfflineZone>,
): OfflineZoneGap? {
    var nearest: OfflineZoneGap? = null
    for (zone in zones) {
        if (zone.contains(latitude, longitude)) return null
        val gap = zone.distanceToEdgeKm(latitude, longitude)
        if (nearest == null || gap < nearest.distanceKm) {
            nearest = OfflineZoneGap(zone, gap)
        }
    }
    return nearest
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0088
    val deltaLat = Math.toRadians(lat2 - lat1)
    val deltaLon = Math.toRadians(lon2 - lon1)
    val a = sin(deltaLat / 2) * sin(deltaLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(deltaLon / 2) * sin(deltaLon / 2)
    return 2 * earthRadiusKm * asin(min(1.0, sqrt(a)))
}
