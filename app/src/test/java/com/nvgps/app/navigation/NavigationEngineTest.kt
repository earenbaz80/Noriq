package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationEngineTest {
    private val templates = VoiceTemplates(SpanishVariant.SPAIN)
    private val start = LatLng(40.0, -3.7)
    private val mid = LatLng(40.0045, -3.7)
    private val finish = LatLng(40.009, -3.7)
    private val firstLeg = haversineMeters(start, mid)
    private val secondLeg = haversineMeters(mid, finish)
    private val total = firstLeg + secondLeg

    private fun route(): RouteResult {
        val steps = listOf(
            RouteStep(
                type = 0,
                instruction = "Sal de la calle A.",
                streetName = "Calle A",
                startDistanceMeters = 0.0,
                endDistanceMeters = 0.0,
                lengthMeters = 0.0,
                timeSeconds = 0.0,
            ),
            RouteStep(
                type = 12,
                instruction = "Gira a la derecha en la calle B.",
                streetName = "Calle B",
                startDistanceMeters = firstLeg,
                endDistanceMeters = total,
                lengthMeters = secondLeg,
                timeSeconds = 60.0,
                verbalAlert = "Gira a la derecha en la calle B.",
                verbalPre = "Gira a la derecha en la calle B.",
                verbalSuccinct = "Gira a la derecha.",
                speedLimitKmh = 50,
                laneHint = "derecha",
                laneGuide = LaneGuide(
                    lanes = listOf(
                        LaneInfo(listOf(LaneDirection.LEFT)),
                        LaneInfo(listOf(LaneDirection.THROUGH, LaneDirection.RIGHT)),
                    ),
                    recommendedIndex = 1,
                ),
                signpost = "M-30",
            ),
            RouteStep(
                type = 4,
                instruction = "Llegada a tu destino.",
                streetName = null,
                startDistanceMeters = total,
                endDistanceMeters = total,
                lengthMeters = 0.0,
                timeSeconds = 0.0,
            ),
        )
        return RouteResult(
            geometry = listOf(start, mid, finish),
            steps = steps,
            distanceMeters = total,
            durationSeconds = 120.0,
        )
    }

    private fun pointAtDistance(meters: Double): LatLng {
        val fraction = (meters / total).coerceIn(0.0, 1.0)
        return LatLng(
            latitude = start.latitude + (finish.latitude - start.latitude) * fraction,
            longitude = start.longitude,
        )
    }

    @Test
    fun beginAnnouncesStartAndEarlyWithGuidanceExtras() {
        val session = NavigationSession(route(), templates = templates)
        val update = session.begin(start.latitude, start.longitude, 5f)
        assertTrue(session.hasStarted)
        assertFalse(update.guidance.arrived)
        assertFalse(update.guidance.offRoute)
        assertFalse(update.guidance.isFinalStep)
        assertEquals("Gira a la derecha en la calle B.", update.guidance.instruction)
        assertEquals(12, update.guidance.maneuverType)
        assertEquals(50, update.guidance.speedLimitKmh)
        assertEquals("derecha", update.guidance.laneHint)
        assertEquals(1, update.guidance.laneGuide?.recommendedIndex)
        assertEquals(2, update.guidance.laneGuide?.lanes?.size)
        assertEquals("M-30", update.guidance.signpost)
        assertEquals(firstLeg, update.guidance.distanceToManeuverMeters, 1.0)
        assertEquals(total, update.guidance.remainingDistanceMeters, 1.0)
        assertEquals(120.0, update.guidance.remainingDurationSeconds, 0.5)
        assertEquals(0.0, update.guidance.distanceFromRouteMeters, 1.5)
        assertEquals(0.0, update.guidance.routeBearing, 0.5)

        assertEquals(2, update.announcements.size)
        val (startMsg, earlyMsg) = update.announcements
        assertEquals(VoicePhase.START, startMsg.phase)
        assertTrue(startMsg.flush)
        assertEquals("Navegación iniciada. Sal de la calle A.", startMsg.text)
        assertEquals(VoicePhase.EARLY, earlyMsg.phase)
        assertFalse(earlyMsg.flush)
        assertTrue(earlyMsg.text.startsWith("En 500 metros, gira a la derecha en la calle B."))
    }

    @Test
    fun keepsTextAndVoiceLaneHintWithoutVisualGuide() {
        val base = route()
        val steps = base.steps.mapIndexed { index, step ->
            if (index == 1) step.copy(laneGuide = null) else step
        }
        val session = NavigationSession(base.copy(steps = steps), templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)
        assertEquals("derecha", begin.guidance.laneHint)
        assertNull(begin.guidance.laneGuide)

        val preparePoint = pointAtDistance(150.0)
        val prepare = session.update(preparePoint.latitude, preparePoint.longitude, 5f)
        val laneMsg = prepare.announcements.firstOrNull { it.phase == VoicePhase.LANE }
        assertNotNull(laneMsg)
        assertEquals("Carril: derecha", laneMsg!!.text)
    }

    @Test
    fun announcesSpeedLimitChangesDuringNavigation() {
        val p0 = LatLng(40.0, -3.7)
        val p1 = LatLng(40.003, -3.7)
        val p2 = LatLng(40.006, -3.7)
        val p3 = LatLng(40.009, -3.7)
        val d1 = haversineMeters(p0, p1)
        val d2 = d1 + haversineMeters(p1, p2)
        val d3 = d2 + haversineMeters(p2, p3)
        val speedRoute = RouteResult(
            geometry = listOf(p0, p1, p2, p3),
            steps = listOf(
                RouteStep(
                    type = 0,
                    instruction = "Sal de la calle A.",
                    streetName = "Calle A",
                    startDistanceMeters = 0.0,
                    endDistanceMeters = 0.0,
                    lengthMeters = 0.0,
                    timeSeconds = 0.0,
                ),
                RouteStep(
                    type = 10,
                    instruction = "Gira a la derecha en la calle B.",
                    streetName = "Calle B",
                    startDistanceMeters = d1,
                    endDistanceMeters = d2,
                    lengthMeters = d2 - d1,
                    timeSeconds = 30.0,
                    speedLimitKmh = 50,
                ),
                RouteStep(
                    type = 10,
                    instruction = "Gira a la izquierda en la calle C.",
                    streetName = "Calle C",
                    startDistanceMeters = d2,
                    endDistanceMeters = d3,
                    lengthMeters = d3 - d2,
                    timeSeconds = 30.0,
                    speedLimitKmh = 30,
                ),
                RouteStep(
                    type = 4,
                    instruction = "Llegada a tu destino.",
                    streetName = null,
                    startDistanceMeters = d3,
                    endDistanceMeters = d3,
                    lengthMeters = 0.0,
                    timeSeconds = 0.0,
                ),
            ),
            distanceMeters = d3,
            durationSeconds = 60.0,
        )
        fun pointAt(meters: Double): LatLng {
            val fraction = (meters / d3).coerceIn(0.0, 1.0)
            return LatLng(p0.latitude + (p3.latitude - p0.latitude) * fraction, -3.7)
        }

        val session = NavigationSession(speedRoute, templates = templates)
        val begin = session.begin(p0.latitude, p0.longitude, 5f)
        assertEquals(50, begin.guidance.speedLimitKmh)
        assertFalse(begin.announcements.any { it.phase == VoicePhase.SPEED_LIMIT })

        val changedPoint = pointAt(d1 + 15.0)
        val changed = session.update(changedPoint.latitude, changedPoint.longitude, 5f)
        assertEquals(30, changed.guidance.speedLimitKmh)
        val speedMsg = changed.announcements.singleOrNull { it.phase == VoicePhase.SPEED_LIMIT }
        assertNotNull(speedMsg)
        assertEquals("Límite 30 km/h.", speedMsg!!.text)

        val repeatedPoint = pointAt(d1 + 80.0)
        val repeated = session.update(repeatedPoint.latitude, repeatedPoint.longitude, 5f)
        assertFalse(repeated.announcements.any { it.phase == VoicePhase.SPEED_LIMIT })
    }

    @Test
    fun announcesOsmSpeedLimitSignsInsideSameStep() {
        val signProgress = total / 2.0
        val signRoute = RouteResult(
            geometry = listOf(start, mid, finish),
            steps = listOf(
                RouteStep(
                    type = 0,
                    instruction = "Sal de la calle A.",
                    streetName = "Calle A",
                    startDistanceMeters = 0.0,
                    endDistanceMeters = 0.0,
                    lengthMeters = 0.0,
                    timeSeconds = 0.0,
                ),
                RouteStep(
                    type = 0,
                    instruction = "Sigue por la calle A.",
                    streetName = "Calle A",
                    startDistanceMeters = 0.0,
                    endDistanceMeters = total,
                    lengthMeters = total,
                    timeSeconds = 120.0,
                    speedLimitKmh = 50,
                ),
                RouteStep(
                    type = 4,
                    instruction = "Llegada a tu destino.",
                    streetName = null,
                    startDistanceMeters = total,
                    endDistanceMeters = total,
                    lengthMeters = 0.0,
                    timeSeconds = 0.0,
                ),
            ),
            distanceMeters = total,
            durationSeconds = 120.0,
            speedLimitSigns = listOf(
                SpeedLimitSign(routeProgressMeters = 0.0, speedLimitKmh = 50),
                SpeedLimitSign(routeProgressMeters = signProgress, speedLimitKmh = 30),
            ),
        )
        val session = NavigationSession(signRoute, templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)
        assertEquals(50, begin.guidance.speedLimitKmh)
        assertFalse(begin.announcements.any { it.phase == VoicePhase.SPEED_LIMIT })

        val beforeSign = pointAtDistance(signProgress - 60.0)
        val stillOld = session.update(beforeSign.latitude, beforeSign.longitude, 5f)
        assertEquals(50, stillOld.guidance.speedLimitKmh)
        assertFalse(stillOld.announcements.any { it.phase == VoicePhase.SPEED_LIMIT })

        val afterSign = pointAtDistance(signProgress + 20.0)
        val changed = session.update(afterSign.latitude, afterSign.longitude, 5f)
        assertEquals(30, changed.guidance.speedLimitKmh)
        val speedMsg = changed.announcements.singleOrNull { it.phase == VoicePhase.SPEED_LIMIT }
        assertNotNull(speedMsg)
        assertEquals("Límite 30 km/h.", speedMsg!!.text)

        val later = pointAtDistance(signProgress + 120.0)
        val repeated = session.update(later.latitude, later.longitude, 5f)
        assertEquals(30, repeated.guidance.speedLimitKmh)
        assertFalse(repeated.announcements.any { it.phase == VoicePhase.SPEED_LIMIT })
    }

    @Test
    fun appliesEnrichedRouteAfterStartAndUsesSigns() {
        val base = route()
        val signProgress = firstLeg + secondLeg / 2.0
        val enriched = base.copy(
            speedLimitSigns = listOf(
                SpeedLimitSign(routeProgressMeters = signProgress, speedLimitKmh = 60),
            ),
        )
        val session = NavigationSession(base, templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)
        assertEquals(50, begin.guidance.speedLimitKmh)
        val before = pointAtDistance(signProgress - 40.0)
        val beforeUpdate = session.update(before.latitude, before.longitude, 5f)
        assertEquals(50, beforeUpdate.guidance.speedLimitKmh)

        val applied = session.applyEnrichedRoute(enriched)
        assertNotNull(applied)
        assertEquals(50, applied!!.guidance.speedLimitKmh)

        val after = pointAtDistance(signProgress + 20.0)
        val changed = session.update(after.latitude, after.longitude, 5f)
        assertEquals(60, changed.guidance.speedLimitKmh)
        val speedMsg = changed.announcements.singleOrNull { it.phase == VoicePhase.SPEED_LIMIT }
        assertNotNull(speedMsg)
        assertEquals("Límite 60 km/h.", speedMsg!!.text)

        val lateSession = NavigationSession(base, templates = templates)
        lateSession.begin(start.latitude, start.longitude, 5f)
        lateSession.update(after.latitude, after.longitude, 5f)
        val lateApplied = lateSession.applyEnrichedRoute(enriched)
        assertNotNull(lateApplied)
        assertEquals(60, lateApplied!!.guidance.speedLimitKmh)
    }

    @Test
    fun reportsCurrentStreetAndClearsItOnArrival() {
        val session = NavigationSession(route(), templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)
        assertEquals("Calle A", begin.guidance.currentStreet)

        val afterTurn = pointAtDistance(600.0)
        val advancing = session.update(afterTurn.latitude, afterTurn.longitude, 5f)
        assertEquals("Calle B", advancing.guidance.currentStreet)

        val arrived = session.update(finish.latitude, finish.longitude, 5f)
        assertTrue(arrived.guidance.arrived)
        assertNull(arrived.guidance.currentStreet)
    }

    @Test
    fun beginUsesCustomOpeningMessage() {
        val session = NavigationSession(route(), "Ruta recalculada.", templates)
        val update = session.begin(start.latitude, start.longitude, 5f)
        assertEquals(
            "Ruta recalculada. Sal de la calle A.",
            update.announcements.first().text,
        )
    }

    @Test
    fun phasesGoFromLaneAndPrepareToApproachAndImmediate() {
        val session = NavigationSession(route(), templates = templates)
        session.begin(start.latitude, start.longitude, 5f)

        val preparePoint = pointAtDistance(150.0)
        val prepare = session.update(preparePoint.latitude, preparePoint.longitude, 5f)
        assertTrue(prepare.announcements.any { it.phase == VoicePhase.LANE && it.text == "Carril: derecha" })
        val prepareMsg = prepare.announcements.firstOrNull { it.phase == VoicePhase.PREPARE }
        assertNotNull(prepareMsg)
        assertTrue(prepareMsg!!.text.startsWith("En 350 metros, gira a la derecha en la calle B."))

        val approachPoint = pointAtDistance(470.0)
        val approach = session.update(approachPoint.latitude, approachPoint.longitude, 5f)
        val approachMsg = approach.announcements.singleOrNull { it.phase == VoicePhase.APPROACH }
        assertNotNull(approachMsg)
        assertTrue(approachMsg!!.text.startsWith("En 30 metros, gira a la derecha en la calle B."))
        assertFalse(approach.announcements.any { it.phase == VoicePhase.LANE })

        val immediatePoint = pointAtDistance(490.0)
        val immediate = session.update(immediatePoint.latitude, immediatePoint.longitude, 5f)
        val immediateMsg = immediate.announcements.singleOrNull { it.phase == VoicePhase.IMMEDIATE }
        assertNotNull(immediateMsg)
        assertEquals("Gira a la derecha.", immediateMsg!!.text)
        assertFalse(immediate.announcements.any { it.phase == VoicePhase.APPROACH })
    }

    @Test
    fun advanceFinalStepAndArrival() {
        val session = NavigationSession(route(), templates = templates)
        session.begin(start.latitude, start.longitude, 5f)
        val afterTurn = pointAtDistance(600.0)
        val advancing = session.update(afterTurn.latitude, afterTurn.longitude, 5f)
        assertTrue(advancing.announcements.isEmpty())
        assertTrue(advancing.guidance.isFinalStep)
        assertFalse(advancing.guidance.arrived)
        assertEquals("Llegada a tu destino.", advancing.guidance.instruction)
        assertEquals(50, advancing.guidance.speedLimitKmh)
        assertTrue(advancing.guidance.distanceToManeuverMeters < 500.0)

        val arrived = session.update(finish.latitude, finish.longitude, 5f)
        assertTrue(arrived.guidance.arrived)
        assertNull(arrived.guidance.speedLimitKmh)
        assertEquals(1, arrived.announcements.size)
        val msg = arrived.announcements.single()
        assertEquals(VoicePhase.ARRIVED, msg.phase)
        assertTrue(msg.flush)
        assertEquals("Has llegado a tu destino.", msg.text)
        assertEquals(0.0, arrived.guidance.remainingDistanceMeters, 1.0)
    }

    @Test
    fun importedRouteKeepsSpeedLimitUntilArrival() {
        val imported = RouteResult(
            geometry = listOf(start, mid, finish),
            steps = listOf(
                RouteStep(
                    type = 0,
                    instruction = "Sigue la ruta importada.",
                    streetName = null,
                    startDistanceMeters = 0.0,
                    endDistanceMeters = total,
                    lengthMeters = total,
                    timeSeconds = 120.0,
                    speedLimitKmh = 50,
                ),
                RouteStep(
                    type = 4,
                    instruction = "Llegada a tu destino.",
                    streetName = null,
                    startDistanceMeters = total,
                    endDistanceMeters = total,
                    lengthMeters = 0.0,
                    timeSeconds = 0.0,
                ),
            ),
            distanceMeters = total,
            durationSeconds = 120.0,
            isImported = true,
        )
        val session = NavigationSession(imported, templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)
        assertEquals(50, begin.guidance.speedLimitKmh)

        val middle = pointAtDistance(total / 2.0)
        val update = session.update(middle.latitude, middle.longitude, 5f)
        assertEquals(50, update.guidance.speedLimitKmh)

        val arrived = session.update(finish.latitude, finish.longitude, 5f)
        assertTrue(arrived.guidance.arrived)
        assertNull(arrived.guidance.speedLimitKmh)
    }

    @Test
    fun offRouteRequiresConsecutiveFixesAndSilencesAnnouncements() {
        val session = NavigationSession(route(), templates = templates)
        session.begin(start.latitude, start.longitude, 5f)
        val offLongitude = start.longitude + 0.01
        val first = session.update(start.latitude, offLongitude, 10f)
        assertFalse(first.guidance.offRoute)
        val second = session.update(start.latitude, offLongitude, 10f)
        assertTrue(second.guidance.offRoute)
        assertTrue(second.guidance.distanceFromRouteMeters > 500.0)
        assertTrue(second.announcements.isEmpty())

        val back = session.update(start.latitude, start.longitude, 10f)
        assertFalse(back.guidance.offRoute)
    }

    @Test
    fun beginAtDestinationArrivesImmediately() {
        val session = NavigationSession(route(), templates = templates)
        val update = session.begin(finish.latitude, finish.longitude, 5f)
        assertTrue(update.guidance.arrived)
        val msg = update.announcements.single()
        assertEquals(VoicePhase.ARRIVED, msg.phase)
        assertTrue(msg.flush)
    }
}
