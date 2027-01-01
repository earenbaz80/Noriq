package com.nvgps.app.navigation

import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val CRUISE_MATCH_METERS = 38.0
private const val CRUISE_ZONE_MATCH_METERS = 38.0
private const val CRUISE_RADAR_ALERT_METERS = 450.0
private const val CRUISE_RADAR_VISIBLE_METERS = 650.0
private const val CRUISE_RADAR_CORRIDOR_METERS = 60.0
private const val CRUISE_RADAR_LIMIT_CORRIDOR_METERS = 25.0
private const val CRUISE_ZONE_APPROACH_METERS = 450.0
private const val CRUISE_BBOX_TOLERANCE_DEGREES = 0.0008
private const val CRUISE_MOVING_SPEED_MPS = 2.0f

/** Datos del modo crucero: límite de la vía actual, radares y tramos de velocidad media. */
data class CruiseGuidance(
    val speedLimitKmh: Int? = null,
    val radarDistanceMeters: Double? = null,
    val radarSpeedLimitKmh: Int? = null,
    val radarType: SpeedCameraType? = null,
    /** Solo en modo zona: distancia al borde de la zona de peligro (sin punto exacto). */
    val dangerZoneDistanceMeters: Double? = null,
    val dangerZoneActive: Boolean = false,
    val averageZoneDistanceMeters: Double? = null,
    val averageZoneSpeedLimitKmh: Int? = null,
    val averageZoneActive: Boolean = false,
    val nearbyCameras: List<SpeedCamera> = emptyList(),
    val hasData: Boolean = false,
    /** Nombre de la vía OSM más cercana usada para el límite. */
    val currentStreet: String? = null,
    /** Próxima salida de autopista por delante (`highway=motorway_junction`). */
    val nextExitRef: String? = null,
    val nextExitName: String? = null,
    val nextExitDistanceMeters: Double? = null,
)

data class CruiseUpdate(
    val guidance: CruiseGuidance,
    val announcements: List<NavigationAnnouncement> = emptyList(),
)

/**
 * Modo crucero: sigue la posición GPS sin una ruta, busca la vía OSM más
 * cercana para mostrar su límite de velocidad y avisa de los radares que hay
 * delante y de los tramos de velocidad media. Los datos pueden venir de
 * Overpass o de las zonas descargadas.
 */
class CruiseSession(
    private val templates: VoiceTemplates = VoiceTemplates.forLocale(Locale.getDefault()),
) {
    private data class CruiseWay(
        val nodes: List<LatLng>,
        val forwardLimitKmh: Int?,
        val backwardLimitKmh: Int?,
        val minLat: Double,
        val maxLat: Double,
        val minLon: Double,
        val maxLon: Double,
        val name: String? = null,
    )

    private data class CruiseZone(
        val zone: AverageSpeedZone,
        val minLat: Double,
        val maxLat: Double,
        val minLon: Double,
        val maxLon: Double,
    )

    private data class CameraDistance(
        val camera: SpeedCamera,
        val distanceMeters: Double,
        val lateralMeters: Double,
    )

    private data class ZoneApproach(
        val distanceMeters: Double,
        val speedLimitKmh: Int?,
    )

    private data class RoadMatch(
        val limitKmh: Int,
        val streetName: String?,
    )

    private data class ExitApproach(
        val ref: String?,
        val name: String?,
        val distanceMeters: Double,
    )

    private var ways: List<CruiseWay> = emptyList()
    private var cameras: List<SpeedCamera> = emptyList()
    private var zones: List<CruiseZone> = emptyList()
    private var junctions: List<OsmJunction> = emptyList()
    private val alertedCameras = HashSet<Long>()
    private val alertedDangerZones = HashSet<Long>()
    private var insideDangerZoneId: Long? = null
    private var previousLimitKmh: Int? = null
    private var lastHeading: Float? = null
    private var insideAverageZoneId: String? = null

    val hasData: Boolean
        get() = ways.isNotEmpty() || cameras.isNotEmpty() || zones.isNotEmpty()

    fun reset() {
        ways = emptyList()
        cameras = emptyList()
        zones = emptyList()
        junctions = emptyList()
        alertedCameras.clear()
        alertedDangerZones.clear()
        insideDangerZoneId = null
        previousLimitKmh = null
        lastHeading = null
        insideAverageZoneId = null
    }

    /** Carga o reemplaza los datos OSM de la zona actual sin perder los avisos ya hechos. */
    fun updateData(response: OsmRoadResponse?) {
        if (response == null) {
            ways = emptyList()
            cameras = emptyList()
            zones = emptyList()
            junctions = emptyList()
            insideAverageZoneId = null
            return
        }
        val newWays = ArrayList<CruiseWay>(response.ways.size)
        for (way in response.ways) {
            if (way.nodes.size < 2) continue
            val tags = way.tags
            val forward = OsmRoadData.parseSpeedLimitKmh(
                tags["maxspeed:forward"] ?: tags["maxspeed"],
            )
            val backward = OsmRoadData.parseSpeedLimitKmh(
                tags["maxspeed:backward"] ?: tags["maxspeed"],
            )
            if (forward == null && backward == null) continue
            var minLat = Double.MAX_VALUE
            var maxLat = -Double.MAX_VALUE
            var minLon = Double.MAX_VALUE
            var maxLon = -Double.MAX_VALUE
            for (node in way.nodes) {
                if (node.latitude < minLat) minLat = node.latitude
                if (node.latitude > maxLat) maxLat = node.latitude
                if (node.longitude < minLon) minLon = node.longitude
                if (node.longitude > maxLon) maxLon = node.longitude
            }
            newWays.add(
                CruiseWay(
                    nodes = way.nodes,
                    forwardLimitKmh = forward,
                    backwardLimitKmh = backward,
                    minLat = minLat,
                    maxLat = maxLat,
                    minLon = minLon,
                    maxLon = maxLon,
                    name = tags["name"]?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }
        ways = newWays
        junctions = response.junctions
            .asSequence()
            .filter { junction ->
                junction.latitude.isFinite() && junction.longitude.isFinite() &&
                    junction.latitude in -90.0..90.0 && junction.longitude in -180.0..180.0
            }
            .distinctBy { it.id }
            .toList()

        val newZones = ArrayList<CruiseZone>(response.averageSpeedZones.size)
        for (zone in response.averageSpeedZones) {
            if (zone.id.isBlank() || zone.path.size < 2) continue
            if (zone.path.any { node ->
                    !node.latitude.isFinite() || !node.longitude.isFinite() ||
                        node.latitude !in -90.0..90.0 || node.longitude !in -180.0..180.0
                }
            ) {
                continue
            }
            var minLat = Double.MAX_VALUE
            var maxLat = -Double.MAX_VALUE
            var minLon = Double.MAX_VALUE
            var maxLon = -Double.MAX_VALUE
            for (node in zone.path) {
                if (node.latitude < minLat) minLat = node.latitude
                if (node.latitude > maxLat) maxLat = node.latitude
                if (node.longitude < minLon) minLon = node.longitude
                if (node.longitude > maxLon) maxLon = node.longitude
            }
            newZones.add(
                CruiseZone(
                    zone = zone.copy(routeStartMeters = null, routeEndMeters = null),
                    minLat = minLat,
                    maxLat = maxLat,
                    minLon = minLon,
                    maxLon = maxLon,
                ),
            )
        }
        zones = newZones.distinctBy { it.zone.id }
        if (insideAverageZoneId != null && zones.none { it.zone.id == insideAverageZoneId }) {
            insideAverageZoneId = null
        }

        cameras = response.cameras
            .asSequence()
            .filter { camera ->
                camera.latitude.isFinite() && camera.longitude.isFinite() &&
                    camera.latitude in -90.0..90.0 && camera.longitude in -180.0..180.0
            }
            .distinctBy { it.id }
            .toList()
        if (insideDangerZoneId != null && cameras.none { it.id == insideDangerZoneId }) {
            insideDangerZoneId = null
        }
    }

    fun update(
        latitude: Double,
        longitude: Double,
        speedMetersPerSecond: Float,
        bearingDegrees: Float?,
        radarAlertsAllowed: Boolean,
        announceSpeedLimit: Boolean,
        dangerZoneAlerts: Boolean = false,
    ): CruiseUpdate {
        if (!latitude.isFinite() || !longitude.isFinite()) {
            return CruiseUpdate(CruiseGuidance(hasData = hasData))
        }
        val moving = speedMetersPerSecond >= CRUISE_MOVING_SPEED_MPS
        val validBearing = bearingDegrees?.takeIf { moving && it.isFinite() }
        if (validBearing != null) lastHeading = validBearing
        val heading = validBearing ?: lastHeading

        val announcements = ArrayList<NavigationAnnouncement>()
        val road = matchRoad(latitude, longitude, heading)
        val roadLimit = road?.limitKmh
        val activeZone = matchAverageZone(latitude, longitude, heading)
        val effectiveLimit = activeZone?.speedLimitKmh ?: roadLimit
        val nextExit = nextHighwayExit(latitude, longitude, heading)

        var zoneEntryAnnounced = false
        if (radarAlertsAllowed) {
            if (activeZone != null && activeZone.id != insideAverageZoneId) {
                insideAverageZoneId = activeZone.id
                zoneEntryAnnounced = true
                announcements.add(
                    NavigationAnnouncement(
                        text = templates.averageSpeedZoneEntry(
                            activeZone.speedLimitKmh ?: effectiveLimit,
                        ),
                        phase = VoicePhase.AVERAGE_SPEED_ZONE,
                    ),
                )
            } else if (activeZone == null && insideAverageZoneId != null) {
                insideAverageZoneId = null
                announcements.add(
                    NavigationAnnouncement(
                        text = templates.averageSpeedZoneExit(),
                        phase = VoicePhase.AVERAGE_SPEED_ZONE,
                    ),
                )
            }
        }
        if (
            announceSpeedLimit && effectiveLimit != null &&
            effectiveLimit != previousLimitKmh && !zoneEntryAnnounced
        ) {
            announcements.add(
                NavigationAnnouncement(
                    text = templates.speedLimit(effectiveLimit),
                    phase = VoicePhase.SPEED_LIMIT,
                ),
            )
        }
        previousLimitKmh = effectiveLimit

        var radarDistance: Double? = null
        var radarLimit: Int? = null
        var radarType: SpeedCameraType? = null
        var nearbyCameras: List<SpeedCamera> = emptyList()
        var dangerZoneDistance: Double? = null
        var dangerZoneActive = false
        if (radarAlertsAllowed && cameras.isNotEmpty()) {
            val matches = findCamerasAhead(latitude, longitude, heading)
            nearbyCameras = matches.map { it.camera }
            val nearest = matches.firstOrNull()
            if (nearest != null) {
                radarDistance = nearest.distanceMeters
                radarLimit = nearest.camera.speedLimitKmh
                    ?: effectiveLimit.takeIf {
                        nearest.lateralMeters <= CRUISE_RADAR_LIMIT_CORRIDOR_METERS
                    }
                radarType = nearest.camera.type
                if (
                    nearest.distanceMeters <= CRUISE_RADAR_ALERT_METERS &&
                    alertedCameras.add(nearest.camera.id)
                ) {
                    announcements.add(
                        NavigationAnnouncement(
                            text = templates.radar(
                                nearest.distanceMeters,
                                radarLimit,
                                nearest.camera.type,
                            ),
                            phase = VoicePhase.RADAR,
                        ),
                    )
                }
            }
        } else if (dangerZoneAlerts && cameras.isNotEmpty()) {
            // Modo zona: aviso aproximado, sin punto exacto, tipo ni límite de la cámara.
            val matches = findCamerasAhead(
                latitude,
                longitude,
                heading,
                CRUISE_RADAR_VISIBLE_METERS + DANGER_ZONE_RADIUS_METERS,
            )
            val inside = matches.firstOrNull { it.distanceMeters <= DANGER_ZONE_RADIUS_METERS }
            val previous = insideDangerZoneId
            if (inside != null) {
                dangerZoneActive = true
                if (previous == null) {
                    announcements.add(
                        NavigationAnnouncement(
                            text = templates.dangerZoneEntry(),
                            phase = VoicePhase.DANGER_ZONE,
                        ),
                    )
                }
                insideDangerZoneId = inside.camera.id
            } else {
                if (previous != null) {
                    insideDangerZoneId = null
                    announcements.add(
                        NavigationAnnouncement(
                            text = templates.dangerZoneExit(),
                            phase = VoicePhase.DANGER_ZONE,
                        ),
                    )
                }
                val upcoming = matches.firstOrNull()
                if (upcoming != null) {
                    val distance = (upcoming.distanceMeters - DANGER_ZONE_RADIUS_METERS)
                        .coerceAtLeast(0.0)
                    dangerZoneDistance = distance
                    if (
                        distance <= CRUISE_RADAR_ALERT_METERS &&
                        alertedDangerZones.add(upcoming.camera.id)
                    ) {
                        announcements.add(
                            NavigationAnnouncement(
                                text = templates.dangerZone(distance),
                                phase = VoicePhase.DANGER_ZONE,
                            ),
                        )
                    }
                }
            }
        }

        val zoneApproach = if (radarAlertsAllowed && activeZone == null) {
            upcomingZoneApproach(latitude, longitude, heading)
        } else {
            null
        }

        return CruiseUpdate(
            guidance = CruiseGuidance(
                speedLimitKmh = effectiveLimit,
                radarDistanceMeters = radarDistance,
                radarSpeedLimitKmh = radarLimit,
                radarType = radarType,
                dangerZoneDistanceMeters = dangerZoneDistance,
                dangerZoneActive = dangerZoneActive,
                averageZoneDistanceMeters = if (radarAlertsAllowed) zoneApproach?.distanceMeters else null,
                averageZoneSpeedLimitKmh = if (radarAlertsAllowed) {
                    activeZone?.speedLimitKmh ?: zoneApproach?.speedLimitKmh
                } else {
                    null
                },
                averageZoneActive = radarAlertsAllowed && activeZone != null,
                nearbyCameras = nearbyCameras,
                hasData = hasData,
                currentStreet = road?.streetName,
                nextExitRef = nextExit?.ref,
                nextExitName = nextExit?.name,
                nextExitDistanceMeters = nextExit?.distanceMeters,
            ),
            announcements = announcements,
        )
    }

    private fun matchRoad(
        latitude: Double,
        longitude: Double,
        heading: Float?,
    ): RoadMatch? {
        if (ways.isEmpty()) return null
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.1)
        val latTol = CRUISE_BBOX_TOLERANCE_DEGREES
        val lonTol = CRUISE_BBOX_TOLERANCE_DEGREES / cosLat
        val px = longitude * 111_320.0 * cosLat
        val py = latitude * 110_540.0
        var bestDistance = CRUISE_MATCH_METERS
        var best: RoadMatch? = null
        for (way in ways) {
            if (latitude < way.minLat - latTol || latitude > way.maxLat + latTol) continue
            if (longitude < way.minLon - lonTol || longitude > way.maxLon + lonTol) continue
            for (index in 0 until way.nodes.lastIndex) {
                val a = way.nodes[index]
                val b = way.nodes[index + 1]
                val distance = segmentDistanceMeters(px, py, cosLat, a, b)
                if (distance > bestDistance) continue
                val limit = if (heading != null) {
                    val segmentBearing = bearingDegrees(a, b)
                    val angle = abs(shortestAngle(segmentBearing - heading))
                    if (angle <= 90.0) way.forwardLimitKmh else way.backwardLimitKmh
                } else {
                    way.forwardLimitKmh ?: way.backwardLimitKmh
                } ?: continue
                bestDistance = distance
                best = RoadMatch(limitKmh = limit, streetName = way.name)
            }
        }
        return best
    }

    /** Próxima salida de autopista por delante dentro del rumbo de marcha. */
    private fun nextHighwayExit(
        latitude: Double,
        longitude: Double,
        heading: Float?,
    ): ExitApproach? {
        if (heading == null || junctions.isEmpty()) return null
        val origin = LatLng(latitude, longitude)
        var best: ExitApproach? = null
        for (junction in junctions) {
            val ref = junction.ref?.trim()?.takeIf { it.isNotEmpty() }
            val name = junction.name?.trim()?.takeIf { it.isNotEmpty() }
            if (ref == null && name == null) continue
            val target = LatLng(junction.latitude, junction.longitude)
            val distance = haversineMeters(origin, target)
            if (distance < EXIT_MIN_DISTANCE_METERS || distance > EXIT_MAX_DISTANCE_METERS) continue
            val delta = Math.toRadians(shortestAngle(bearingDegrees(origin, target) - heading))
            val forward = distance * cos(delta)
            val lateral = abs(distance * sin(delta))
            if (forward < EXIT_MIN_DISTANCE_METERS || forward > EXIT_MAX_DISTANCE_METERS) continue
            if (lateral > EXIT_MAX_LATERAL_METERS) continue
            if (best == null || distance < best.distanceMeters) {
                best = ExitApproach(ref = ref, name = name, distanceMeters = distance)
            }
        }
        return best
    }

    private fun matchAverageZone(
        latitude: Double,
        longitude: Double,
        heading: Float?,
    ): AverageSpeedZone? {
        if (zones.isEmpty()) return null
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.1)
        val latTol = CRUISE_BBOX_TOLERANCE_DEGREES
        val lonTol = CRUISE_BBOX_TOLERANCE_DEGREES / cosLat
        val px = longitude * 111_320.0 * cosLat
        val py = latitude * 110_540.0
        var bestDistance = CRUISE_ZONE_MATCH_METERS
        var bestZone: AverageSpeedZone? = null
        for (cruiseZone in zones) {
            if (latitude < cruiseZone.minLat - latTol || latitude > cruiseZone.maxLat + latTol) {
                continue
            }
            if (longitude < cruiseZone.minLon - lonTol || longitude > cruiseZone.maxLon + lonTol) {
                continue
            }
            val zone = cruiseZone.zone
            for (index in 0 until zone.path.lastIndex) {
                val a = zone.path[index]
                val b = zone.path[index + 1]
                val distance = segmentDistanceMeters(px, py, cosLat, a, b)
                if (distance > bestDistance) continue
                if (zone.directional && heading != null) {
                    val segmentBearing = bearingDegrees(a, b)
                    val angle = abs(shortestAngle(segmentBearing - heading))
                    if (angle > 90.0) continue
                }
                bestDistance = distance
                bestZone = zone
            }
        }
        return bestZone
    }

    private fun segmentDistanceMeters(
        px: Double,
        py: Double,
        cosLat: Double,
        a: LatLng,
        b: LatLng,
    ): Double {
        val ax = a.longitude * 111_320.0 * cosLat
        val ay = a.latitude * 110_540.0
        val vx = b.longitude * 111_320.0 * cosLat - ax
        val vy = b.latitude * 110_540.0 - ay
        val lengthSquared = vx * vx + vy * vy
        if (lengthSquared <= 1e-9) return Double.POSITIVE_INFINITY
        val t = (((px - ax) * vx + (py - ay) * vy) / lengthSquared).coerceIn(0.0, 1.0)
        return hypot(px - (ax + vx * t), py - (ay + vy * t))
    }

    private fun upcomingZoneApproach(
        latitude: Double,
        longitude: Double,
        heading: Float?,
    ): ZoneApproach? {
        if (zones.isEmpty()) return null
        val origin = LatLng(latitude, longitude)
        var best: ZoneApproach? = null
        for (cruiseZone in zones) {
            val zone = cruiseZone.zone
            val endpoints = if (zone.directional) {
                listOf(zone.path.first())
            } else {
                listOf(zone.path.first(), zone.path.last())
            }
            for (endpoint in endpoints) {
                val distance = haversineMeters(origin, endpoint)
                if (distance > CRUISE_ZONE_APPROACH_METERS) continue
                if (heading != null) {
                    val toEndpoint = bearingDegrees(origin, endpoint)
                    if (abs(shortestAngle(toEndpoint - heading)) > 70.0) continue
                }
                if (best == null || distance < best.distanceMeters) {
                    best = ZoneApproach(distance, zone.speedLimitKmh)
                }
            }
        }
        return best
    }

    private fun findCamerasAhead(
        latitude: Double,
        longitude: Double,
        heading: Float?,
        maxDistance: Double = CRUISE_RADAR_VISIBLE_METERS,
    ): List<CameraDistance> {
        val origin = LatLng(latitude, longitude)
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.1)
        val latTol = maxDistance / 111_320.0 + 0.0005
        val lonTol = latTol / cosLat
        val matches = ArrayList<CameraDistance>()
        for (camera in cameras) {
            if (abs(camera.latitude - latitude) > latTol) continue
            if (abs(camera.longitude - longitude) > lonTol) continue
            val distance = haversineMeters(origin, LatLng(camera.latitude, camera.longitude))
            if (distance > maxDistance) continue
            val lateral: Double
            if (heading != null) {
                val toCamera = bearingDegrees(origin, LatLng(camera.latitude, camera.longitude))
                val delta = Math.toRadians(shortestAngle(toCamera - heading))
                val forward = distance * cos(delta)
                if (forward < -10.0) continue
                lateral = abs(distance * sin(delta))
                // La zona de peligro se anuncia más lejos: se admite más margen lateral.
                val corridor = if (maxDistance > CRUISE_RADAR_VISIBLE_METERS) {
                    CRUISE_RADAR_CORRIDOR_METERS * 2.0
                } else {
                    CRUISE_RADAR_CORRIDOR_METERS
                }
                if (lateral > corridor) continue
            } else {
                lateral = Double.MAX_VALUE
            }
            matches.add(CameraDistance(camera, distance, lateral))
        }
        matches.sortBy { it.distanceMeters }
        if (matches.isEmpty()) return emptyList()
        return matches.take(MAX_NEARBY_CAMERAS)
    }

    private fun shortestAngle(degrees: Double): Double {
        var value = (degrees + 180.0) % 360.0
        if (value < 0.0) value += 360.0
        return value - 180.0
    }

    private companion object {
        const val MAX_NEARBY_CAMERAS = 40
        const val EXIT_MIN_DISTANCE_METERS = 25.0
        const val EXIT_MAX_DISTANCE_METERS = 2500.0
        const val EXIT_MAX_LATERAL_METERS = 120.0
    }
}
