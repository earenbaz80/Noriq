package com.nvgps.app.navigation

import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot

const val ARRIVAL_RADIUS_METERS = 22.0

private const val PASS_TOLERANCE_METERS = 4.0
private const val EARLY_DISTANCE_METERS = 1200.0
private const val PREPARE_DISTANCE_METERS = 400.0
private const val FINAL_DISTANCE_METERS = 60.0
private const val IMMEDIATE_DISTANCE_METERS = 15.0
private const val OFF_ROUTE_BASE_METERS = 65.0
private const val OFF_ROUTE_MAX_METERS = 150.0
private const val OFF_ROUTE_CONSECUTIVE_FIXES = 2
private const val RADAR_ALERT_METERS = 450.0
private const val RADAR_VISIBLE_METERS = 650.0
private const val RADAR_PASSED_METERS = 15.0
private const val AVERAGE_ZONE_VISIBLE_METERS = 450.0
private const val SPEED_SIGN_PASS_TOLERANCE_METERS = 1.0

data class NavigationAnnouncement(
    val text: String,
    val flush: Boolean = false,
    val phase: VoicePhase = VoicePhase.PREPARE,
)

data class NavigationGuidance(
    val instruction: String,
    val maneuverType: Int,
    val distanceToManeuverMeters: Double,
    val remainingDistanceMeters: Double,
    val remainingDurationSeconds: Double,
    val distanceFromRouteMeters: Double,
    val routeBearing: Double,
    val isFinalStep: Boolean,
    val arrived: Boolean,
    val offRoute: Boolean,
    val speedLimitKmh: Int? = null,
    val laneHint: String? = null,
    val laneGuide: LaneGuide? = null,
    val signpost: String? = null,
    val radarDistanceMeters: Double? = null,
    val radarSpeedLimitKmh: Int? = null,
    val radarType: SpeedCameraType? = null,
    /** Solo en modo zona: distancia al borde de la zona de peligro (sin punto exacto). */
    val dangerZoneDistanceMeters: Double? = null,
    val dangerZoneActive: Boolean = false,
    val averageZoneDistanceMeters: Double? = null,
    val averageZoneSpeedLimitKmh: Int? = null,
    val averageZoneActive: Boolean = false,
    /** Nombre de la calle por la que se circula ahora mismo. */
    val currentStreet: String? = null,
)

data class NavigationUpdate(
    val guidance: NavigationGuidance,
    val announcements: List<NavigationAnnouncement>,
)

private data class RouteMatch(
    val progressMeters: Double,
    val distanceMeters: Double,
    val bearingDegrees: Double,
)

/**
 * Sigue el avance por una ruta: empareja la ubicación con la geometría,
 * calcula la distancia a la próxima maniobra y prepara los avisos de voz.
 */
class NavigationSession(
    route: RouteResult,
    val openingMessage: String? = null,
    val templates: VoiceTemplates = VoiceTemplates.forLocale(Locale.getDefault()),
) {
    /** Ruta activa; puede recibir datos OSM en segundo plano sin reiniciar el seguimiento. */
    var route: RouteResult = route
        private set

    private val cumulative: DoubleArray
    private val totalDistance: Double

    private var upcomingIndex = if (route.steps.size > 1) 1 else 0
    private var progressMeters = 0.0
    private var started = false
    private var arrived = false
    private var earlySpoken = false
    private var prepareSpoken = false
    private var finalSpoken = false
    private var immediateSpoken = false
    private var laneSpoken = false
    private var lastSpeedLimitKmh: Int? = null
    private var offRouteCount = 0
    private var startSnapDistance = 0.0
    private var lastMatch: RouteMatch? = null
    private var lastOffRoute = false
    private var cameras: List<SpeedCamera> = route.speedCameras
        .filter { it.routeProgressMeters.isFinite() }
        .sortedBy { it.routeProgressMeters }
    private val alertedCameras = HashSet<Long>()
    private val alertedDangerZones = HashSet<Long>()
    private var insideDangerZoneId: Long? = null
    private var radarMode: RadarAlertMode = RadarAlertMode.FULL
    private var averageZones: List<AverageSpeedZone> = route.averageSpeedZones
        .filter { zone ->
            val start = zone.routeStartMeters
            val end = zone.routeEndMeters
            start != null && end != null && end > start
        }
        .sortedBy { it.routeStartMeters ?: 0.0 }
    private var insideAverageZoneId: String? = null

    val hasStarted: Boolean
        get() = started

    init {
        cumulative = DoubleArray(route.geometry.size)
        for (index in 1 until route.geometry.size) {
            cumulative[index] = cumulative[index - 1] +
                haversineMeters(route.geometry[index - 1], route.geometry[index])
        }
        totalDistance = cumulative.lastOrNull()?.takeIf { it > 0.0 }
            ?: route.distanceMeters.coerceAtLeast(0.0)
    }

    fun begin(
        latitude: Double,
        longitude: Double,
        accuracy: Float,
        radarMode: RadarAlertMode = RadarAlertMode.FULL,
    ): NavigationUpdate {
        this.radarMode = radarMode
        if (radarMode != RadarAlertMode.ZONE) insideDangerZoneId = null
        started = true
        arrived = false
        earlySpoken = false
        prepareSpoken = false
        finalSpoken = false
        immediateSpoken = false
        laneSpoken = false
        lastSpeedLimitKmh = null
        offRouteCount = 0
        alertedCameras.clear()
        alertedDangerZones.clear()
        insideDangerZoneId = null
        insideAverageZoneId = null
        upcomingIndex = if (route.steps.size > 1) 1 else 0

        val match = matchLocation(latitude, longitude, hintProgress = null)
        lastMatch = match
        lastOffRoute = false
        progressMeters = match.progressMeters
        startSnapDistance = match.distanceMeters
        advanceUpcoming()
        lastSpeedLimitKmh = effectiveSpeedLimitKmh()

        val announcements = ArrayList<NavigationAnnouncement>()
        if (isArrivedNow()) {
            arrived = true
            announcements.add(
                NavigationAnnouncement(templates.arrived(), flush = true, phase = VoicePhase.ARRIVED),
            )
        } else {
            val departure = route.steps.firstOrNull()?.instruction?.trim().orEmpty()
            val prefix = openingMessage ?: "Navegación iniciada."
            val opening = if (upcomingIndex > 0 && departure.isNotEmpty()) {
                templates.start(departure, prefix)
            } else {
                prefix
            }
            announcements.add(
                NavigationAnnouncement(opening, flush = true, phase = VoicePhase.START),
            )
            queueUpcomingAnnouncement(announcements)
            queueRadarAnnouncement(announcements)
            queueAverageZoneAnnouncement(announcements)
        }
        return NavigationUpdate(buildGuidance(match, offRoute = false), announcements)
    }

    fun update(
        latitude: Double,
        longitude: Double,
        accuracy: Float,
        radarMode: RadarAlertMode = RadarAlertMode.FULL,
    ): NavigationUpdate {
        this.radarMode = radarMode
        if (radarMode != RadarAlertMode.ZONE) insideDangerZoneId = null
        if (!started) return begin(latitude, longitude, accuracy, radarMode)

        val match = matchLocation(latitude, longitude, hintProgress = progressMeters)
        lastMatch = match
        if (arrived) {
            lastOffRoute = false
            return NavigationUpdate(buildGuidance(match, offRoute = false), emptyList())
        }

        progressMeters = match.progressMeters
        advanceUpcoming()

        val announcements = ArrayList<NavigationAnnouncement>()
        if (isArrivedNow()) {
            arrived = true
            offRouteCount = 0
            lastOffRoute = false
            announcements.add(
                NavigationAnnouncement(templates.arrived(), flush = true, phase = VoicePhase.ARRIVED),
            )
            return NavigationUpdate(buildGuidance(match, offRoute = false), announcements)
        }

        val threshold = (accuracy * 1.5)
            .coerceAtLeast(OFF_ROUTE_BASE_METERS)
            .coerceAtLeast(startSnapDistance + 30.0)
            .coerceAtMost(OFF_ROUTE_MAX_METERS)
        val isOff = match.distanceMeters > threshold
        offRouteCount = if (isOff) offRouteCount + 1 else 0
        val offRoute = offRouteCount >= OFF_ROUTE_CONSECUTIVE_FIXES
        lastOffRoute = offRoute
        if (!offRoute) {
            queueUpcomingAnnouncement(announcements)
            queueRadarAnnouncement(announcements)
            queueAverageZoneAnnouncement(announcements)
            queueSpeedLimitAnnouncement(announcements)
        }
        return NavigationUpdate(buildGuidance(match, offRoute), announcements)
    }

    /**
     * Aplica una ruta enriquecida con datos OSM posteriores al inicio. Conserva el
     * progreso y los avisos ya dados; devuelve la guía actualizada si ya se inició.
     */
    fun applyEnrichedRoute(
        enriched: RouteResult,
        radarMode: RadarAlertMode? = null,
    ): NavigationUpdate? {
        if (enriched.geometry.size != route.geometry.size ||
            enriched.distanceMeters != route.distanceMeters
        ) {
            return null
        }
        if (radarMode != null) {
            this.radarMode = radarMode
            if (radarMode != RadarAlertMode.ZONE) insideDangerZoneId = null
        }
        route = enriched
        cameras = enriched.speedCameras
            .filter { it.routeProgressMeters.isFinite() }
            .sortedBy { it.routeProgressMeters }
        averageZones = enriched.averageSpeedZones
            .filter { zone ->
                val start = zone.routeStartMeters
                val end = zone.routeEndMeters
                start != null && end != null && end > start
            }
            .sortedBy { it.routeStartMeters ?: 0.0 }
        if (!started) return null
        val match = lastMatch ?: return null
        return NavigationUpdate(buildGuidance(match, lastOffRoute), emptyList())
    }

    private fun isArrivedNow(): Boolean = remainingDistance() <= ARRIVAL_RADIUS_METERS

    private fun remainingDistance(): Double =
        (totalDistance - progressMeters).coerceAtLeast(0.0)

    private fun advanceUpcoming() {
        while (
            upcomingIndex < route.steps.lastIndex &&
            progressMeters >= route.steps[upcomingIndex].startDistanceMeters - PASS_TOLERANCE_METERS
        ) {
            upcomingIndex++
            earlySpoken = false
            prepareSpoken = false
            finalSpoken = false
            immediateSpoken = false
            laneSpoken = false
        }
    }

    private fun queueUpcomingAnnouncement(announcements: MutableList<NavigationAnnouncement>) {
        if (route.steps.isEmpty() || upcomingIndex >= route.steps.lastIndex) return
        val step = route.steps[upcomingIndex]
        val distance = (step.startDistanceMeters - progressMeters).coerceAtLeast(0.0)

        val laneHint = step.laneHint?.trim().orEmpty()
        if (laneHint.isNotEmpty() && !laneSpoken && distance <= PREPARE_DISTANCE_METERS) {
            announcements.add(
                NavigationAnnouncement(templates.lane(laneHint), phase = VoicePhase.LANE),
            )
            laneSpoken = true
        }

        when {
            !immediateSpoken && distance <= IMMEDIATE_DISTANCE_METERS -> {
                announcements.add(
                    NavigationAnnouncement(
                        templates.immediate(step),
                        phase = VoicePhase.IMMEDIATE,
                    ),
                )
                immediateSpoken = true
                finalSpoken = true
                prepareSpoken = true
                earlySpoken = true
                laneSpoken = true
            }
            !finalSpoken && distance <= FINAL_DISTANCE_METERS -> {
                announcements.add(
                    NavigationAnnouncement(
                        templates.approach(distance, step),
                        phase = VoicePhase.APPROACH,
                    ),
                )
                finalSpoken = true
                prepareSpoken = true
            }
            !prepareSpoken && distance <= PREPARE_DISTANCE_METERS -> {
                announcements.add(
                    NavigationAnnouncement(
                        templates.prepare(distance, step),
                        phase = VoicePhase.PREPARE,
                    ),
                )
                prepareSpoken = true
                if (distance <= 90.0) {
                    finalSpoken = true
                }
            }
            !earlySpoken && distance <= EARLY_DISTANCE_METERS -> {
                announcements.add(
                    NavigationAnnouncement(
                        templates.early(distance, step),
                        phase = VoicePhase.EARLY,
                    ),
                )
                earlySpoken = true
            }
        }
    }

    private fun upcomingRadar(): SpeedCamera? =
        cameras.firstOrNull { it.routeProgressMeters >= progressMeters - RADAR_PASSED_METERS }

    private fun queueRadarAnnouncement(announcements: MutableList<NavigationAnnouncement>) {
        when (radarMode) {
            RadarAlertMode.FULL -> {
                val camera = upcomingRadar() ?: return
                val distance = (camera.routeProgressMeters - progressMeters).coerceAtLeast(0.0)
                if (distance <= RADAR_ALERT_METERS && alertedCameras.add(camera.id)) {
                    announcements.add(
                        NavigationAnnouncement(
                            templates.radar(distance, camera.speedLimitKmh, camera.type),
                            phase = VoicePhase.RADAR,
                        ),
                    )
                }
            }
            RadarAlertMode.ZONE -> queueDangerZoneAnnouncement(announcements)
            RadarAlertMode.OFF -> Unit
        }
    }

    private fun activeDangerZoneCamera(): SpeedCamera? {
        if (arrived) return null
        return cameras.firstOrNull { camera ->
            val progress = camera.routeProgressMeters
            progressMeters >= progress - DANGER_ZONE_RADIUS_METERS &&
                progressMeters <= progress + DANGER_ZONE_RADIUS_METERS
        }
    }

    private fun upcomingDangerZoneCamera(): SpeedCamera? {
        if (arrived) return null
        return cameras.firstOrNull { camera ->
            camera.routeProgressMeters - DANGER_ZONE_RADIUS_METERS > progressMeters
        }
    }

    private fun queueDangerZoneAnnouncement(announcements: MutableList<NavigationAnnouncement>) {
        val active = activeDangerZoneCamera()
        val previous = insideDangerZoneId
        if (active != null) {
            if (previous == null) {
                announcements.add(
                    NavigationAnnouncement(templates.dangerZoneEntry(), phase = VoicePhase.DANGER_ZONE),
                )
            }
            insideDangerZoneId = active.id
            return
        }
        if (previous != null) {
            insideDangerZoneId = null
            announcements.add(
                NavigationAnnouncement(templates.dangerZoneExit(), phase = VoicePhase.DANGER_ZONE),
            )
            return
        }
        val upcoming = upcomingDangerZoneCamera() ?: return
        val distance = (upcoming.routeProgressMeters - DANGER_ZONE_RADIUS_METERS - progressMeters)
            .coerceAtLeast(0.0)
        if (distance <= RADAR_ALERT_METERS && alertedDangerZones.add(upcoming.id)) {
            announcements.add(
                NavigationAnnouncement(templates.dangerZone(distance), phase = VoicePhase.DANGER_ZONE),
            )
        }
    }

    private fun activeAverageZone(): AverageSpeedZone? =
        if (arrived) {
            null
        } else {
            averageZones.firstOrNull { zone ->
                val start = zone.routeStartMeters ?: return@firstOrNull false
                val end = zone.routeEndMeters ?: return@firstOrNull false
                progressMeters >= start && progressMeters <= end
            }
        }

    private fun upcomingAverageZone(): AverageSpeedZone? =
        if (arrived) {
            null
        } else {
            averageZones.firstOrNull { zone ->
                val start = zone.routeStartMeters ?: return@firstOrNull false
                val end = zone.routeEndMeters ?: return@firstOrNull false
                end > progressMeters && start > progressMeters &&
                    start - progressMeters <= AVERAGE_ZONE_VISIBLE_METERS
            }
        }

    private fun queueAverageZoneAnnouncement(announcements: MutableList<NavigationAnnouncement>) {
        val active = activeAverageZone()
        val previous = insideAverageZoneId
        if (active != null && active.id != previous) {
            insideAverageZoneId = active.id
            announcements.add(
                NavigationAnnouncement(
                    templates.averageSpeedZoneEntry(active.speedLimitKmh),
                    phase = VoicePhase.AVERAGE_SPEED_ZONE,
                ),
            )
        } else if (active == null && previous != null) {
            insideAverageZoneId = null
            announcements.add(
                NavigationAnnouncement(
                    templates.averageSpeedZoneExit(),
                    phase = VoicePhase.AVERAGE_SPEED_ZONE,
                ),
            )
        }
    }

    private fun activeSpeedLimitSign(): SpeedLimitSign? {
        if (arrived || route.speedLimitSigns.isEmpty()) return null
        return route.speedLimitSigns
            .asSequence()
            .filter { it.routeProgressMeters <= progressMeters + SPEED_SIGN_PASS_TOLERANCE_METERS }
            .maxByOrNull { it.routeProgressMeters }
    }

    private fun effectiveSpeedLimitKmh(): Int? =
        activeAverageZone()?.speedLimitKmh
            ?: activeSpeedLimitSign()?.speedLimitKmh
            ?: currentRoadSpeedLimitKmh()

    private fun currentRoadSpeedLimitKmh(): Int? {
        if (arrived || route.steps.isEmpty()) return null
        val step = route.steps.getOrNull(upcomingIndex)
        val isFinal = upcomingIndex >= route.steps.lastIndex
        val speedLimitStep = if (isFinal && step?.type == 4 && upcomingIndex > 0) {
            route.steps[upcomingIndex - 1]
        } else {
            step
        }
        return speedLimitStep?.speedLimitKmh
    }

    private fun queueSpeedLimitAnnouncement(announcements: MutableList<NavigationAnnouncement>) {
        if (arrived) return
        val zoneLimit = activeAverageZone()?.speedLimitKmh
        val detected = zoneLimit
            ?: activeSpeedLimitSign()?.speedLimitKmh
            ?: currentRoadSpeedLimitKmh()
        if (detected == null) {
            lastSpeedLimitKmh = null
            return
        }
        if (detected == lastSpeedLimitKmh) return
        lastSpeedLimitKmh = detected
        // La entrada en un tramo de velocidad media ya tiene su propio aviso.
        if (zoneLimit != null) return
        announcements.add(
            NavigationAnnouncement(
                text = templates.speedLimit(detected),
                phase = VoicePhase.SPEED_LIMIT,
            ),
        )
    }

    private fun buildGuidance(match: RouteMatch, offRoute: Boolean): NavigationGuidance {
        val steps = route.steps
        val step = steps.getOrNull(upcomingIndex)
        val remaining = remainingDistance()
        val isFinal = steps.isEmpty() || upcomingIndex == steps.lastIndex
        val speedLimitStep = if (!arrived && isFinal && step?.type == 4 && upcomingIndex > 0) {
            steps[upcomingIndex - 1]
        } else {
            step
        }
        val distanceToManeuver = if (isFinal) {
            remaining
        } else {
            (step!!.startDistanceMeters - progressMeters).coerceAtLeast(0.0)
        }
        val remainingDuration = if (totalDistance > 0.0) {
            route.durationSeconds * (remaining / totalDistance).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val radar = if (arrived || offRoute || radarMode != RadarAlertMode.FULL) null else upcomingRadar()?.let { camera ->
            val distance = (camera.routeProgressMeters - progressMeters).coerceAtLeast(0.0)
            if (distance <= RADAR_VISIBLE_METERS) camera to distance else null
        }
        val dangerActive = radarMode == RadarAlertMode.ZONE && !arrived && !offRoute &&
            activeDangerZoneCamera() != null
        val dangerDistance = if (radarMode == RadarAlertMode.ZONE && !arrived && !offRoute && !dangerActive) {
            upcomingDangerZoneCamera()?.let { camera ->
                val distance = (camera.routeProgressMeters - DANGER_ZONE_RADIUS_METERS - progressMeters)
                    .coerceAtLeast(0.0)
                distance.takeIf { it <= RADAR_VISIBLE_METERS }
            }
        } else {
            null
        }
        val activeZone = if (arrived || offRoute) null else activeAverageZone()
        val upcomingZone = if (arrived || offRoute || activeZone != null) {
            null
        } else {
            upcomingAverageZone()
        }
        val zoneDistance = upcomingZone?.let { zone ->
            ((zone.routeStartMeters ?: 0.0) - progressMeters).coerceAtLeast(0.0)
        }
        val activeSign = if (arrived) null else activeSpeedLimitSign()
        val currentStep = steps.getOrNull((upcomingIndex - 1).coerceAtLeast(0))
        val currentStreet = if (arrived) {
            null
        } else {
            currentStep?.streetName?.trim()?.takeIf { it.isNotEmpty() }
        }
        return NavigationGuidance(
            instruction = step?.instruction?.trim()?.takeIf { it.isNotEmpty() } ?: "Sigue la ruta.",
            maneuverType = step?.type ?: 0,
            distanceToManeuverMeters = distanceToManeuver,
            remainingDistanceMeters = remaining,
            remainingDurationSeconds = remainingDuration,
            distanceFromRouteMeters = match.distanceMeters,
            routeBearing = if (match.bearingDegrees.isFinite()) match.bearingDegrees else 0.0,
            isFinalStep = isFinal,
            arrived = arrived,
            offRoute = offRoute,
            speedLimitKmh = activeZone?.speedLimitKmh
                ?: activeSign?.speedLimitKmh
                ?: speedLimitStep?.speedLimitKmh,
            laneHint = step?.laneHint,
            laneGuide = step?.laneGuide,
            signpost = step?.signpost,
            radarDistanceMeters = radar?.second,
            radarSpeedLimitKmh = radar?.first?.speedLimitKmh,
            radarType = radar?.first?.type,
            dangerZoneDistanceMeters = dangerDistance,
            dangerZoneActive = dangerActive,
            averageZoneDistanceMeters = zoneDistance,
            averageZoneSpeedLimitKmh = activeZone?.speedLimitKmh ?: upcomingZone?.speedLimitKmh,
            averageZoneActive = activeZone != null,
            currentStreet = currentStreet,
        )
    }

    private fun matchLocation(latitude: Double, longitude: Double, hintProgress: Double?): RouteMatch {
        val geometry = route.geometry
        if (geometry.isEmpty()) return RouteMatch(0.0, 0.0, 0.0)
        if (geometry.size == 1) {
            return RouteMatch(
                progressMeters = 0.0,
                distanceMeters = haversineMeters(LatLng(latitude, longitude), geometry[0]),
                bearingDegrees = 0.0,
            )
        }

        val cosLat = cos(Math.toRadians(latitude))
        var bestGlobal: RouteMatch? = null
        var bestGlobalDistance = Double.MAX_VALUE
        var bestWindow: RouteMatch? = null
        var bestWindowDistance = Double.MAX_VALUE

        for (index in 0 until geometry.size - 1) {
            val a = geometry[index]
            val b = geometry[index + 1]
            val segLength = cumulative[index + 1] - cumulative[index]
            if (segLength <= 0.0) continue

            val ax = (a.longitude - longitude) * 111320.0 * cosLat
            val ay = (a.latitude - latitude) * 110540.0
            val bx = (b.longitude - longitude) * 111320.0 * cosLat
            val by = (b.latitude - latitude) * 110540.0
            val vx = bx - ax
            val vy = by - ay
            val lengthSquared = vx * vx + vy * vy
            if (lengthSquared <= 1e-9) continue

            val t = (-(ax * vx + ay * vy) / lengthSquared).coerceIn(0.0, 1.0)
            val closestX = ax + vx * t
            val closestY = ay + vy * t
            val distance = hypot(closestX, closestY)
            val candidate = RouteMatch(
                progressMeters = cumulative[index] + segLength * t,
                distanceMeters = distance,
                bearingDegrees = bearingDegrees(a, b),
            )

            if (distance < bestGlobalDistance) {
                bestGlobalDistance = distance
                bestGlobal = candidate
            }

            if (
                hintProgress != null &&
                candidate.progressMeters >= hintProgress - 120.0 &&
                candidate.progressMeters <= hintProgress + 700.0 &&
                distance < bestWindowDistance
            ) {
                bestWindowDistance = distance
                bestWindow = candidate
            }
        }

        if (bestWindow != null && bestGlobal != null) {
            return if (bestGlobal.distanceMeters + 25.0 < bestWindow.distanceMeters) {
                bestGlobal
            } else {
                bestWindow
            }
        }
        return bestWindow ?: bestGlobal ?: RouteMatch(progressMeters, 0.0, 0.0)
    }
}
