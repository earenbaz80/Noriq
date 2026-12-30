package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AverageSpeedZoneTest {
    private val start = LatLng(40.0, -3.7)
    private val mid = LatLng(40.0045, -3.7)
    private val finish = LatLng(40.009, -3.7)
    private val total = haversineMeters(start, finish)

    private fun route(): RouteResult = RouteResult(
        geometry = listOf(start, mid, finish),
        steps = listOf(
            RouteStep(
                type = 0,
                instruction = "Sigue recto.",
                streetName = "Calle A",
                startDistanceMeters = 0.0,
                endDistanceMeters = total,
                lengthMeters = total,
                timeSeconds = 120.0,
                speedLimitKmh = 80,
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
    )

    @Test
    fun routeNavigationAnnouncesAverageZoneEntryAndExit() {
        val enriched = OsmRoadData.apply(
            route(),
            OsmRoadResponse(
                averageSpeedZones = listOf(
                    AverageSpeedZone(
                        id = "r1",
                        path = listOf(LatLng(40.002, -3.7), LatLng(40.007, -3.7)),
                        speedLimitKmh = 60,
                        directional = true,
                    ),
                ),
            ),
        )
        assertEquals(1, enriched.averageSpeedZones.size)

        val session = NavigationSession(enriched, templates = VoiceTemplates(SpanishVariant.SPAIN))
        val begin = session.begin(start.latitude, start.longitude, 5f)
        assertFalse(begin.guidance.averageZoneActive)
        assertEquals(60, begin.guidance.averageZoneSpeedLimitKmh)
        assertNotNull(begin.guidance.averageZoneDistanceMeters)
        assertEquals(80, begin.guidance.speedLimitKmh)
        assertTrue(begin.announcements.none { it.phase == VoicePhase.AVERAGE_SPEED_ZONE })

        val inside = session.update(40.0045, -3.7, 5f)
        assertTrue(inside.guidance.averageZoneActive)
        assertEquals(60, inside.guidance.speedLimitKmh)
        val entry = inside.announcements.singleOrNull { it.phase == VoicePhase.AVERAGE_SPEED_ZONE }
        assertNotNull(entry)
        assertEquals(
            "Entras en un tramo de velocidad media. Límite 60 km/h.",
            entry!!.text,
        )

        val stillInside = session.update(40.0055, -3.7, 5f)
        assertTrue(stillInside.guidance.averageZoneActive)
        assertTrue(stillInside.announcements.none { it.phase == VoicePhase.AVERAGE_SPEED_ZONE })

        val after = session.update(40.008, -3.7, 5f)
        assertFalse(after.guidance.averageZoneActive)
        assertEquals(80, after.guidance.speedLimitKmh)
        val exit = after.announcements.singleOrNull { it.phase == VoicePhase.AVERAGE_SPEED_ZONE }
        assertNotNull(exit)
        assertEquals("Sales del tramo de velocidad media.", exit!!.text)
    }

    @Test
    fun oppositeDirectionDoesNotApplyDirectionalZone() {
        val enriched = OsmRoadData.apply(
            route(),
            OsmRoadResponse(
                averageSpeedZones = listOf(
                    AverageSpeedZone(
                        id = "r1",
                        path = listOf(LatLng(40.007, -3.7), LatLng(40.002, -3.7)),
                        speedLimitKmh = 60,
                        directional = true,
                    ),
                ),
            ),
        )
        assertTrue(enriched.averageSpeedZones.isEmpty())
    }
}
