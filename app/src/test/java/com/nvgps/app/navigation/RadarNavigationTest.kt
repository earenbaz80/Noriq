package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarNavigationTest {
    private val templates = VoiceTemplates(SpanishVariant.SPAIN)
    private val start = LatLng(40.0, -3.7)
    private val finish = LatLng(40.018, -3.7)
    private val total = haversineMeters(start, finish)

    private fun routeWithCameras(cameras: List<SpeedCamera>): RouteResult {
        val steps = listOf(
            RouteStep(
                type = 0,
                instruction = "Sigue recto.",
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
        )
        return RouteResult(
            geometry = listOf(start, LatLng((start.latitude + finish.latitude) / 2.0, start.longitude), finish),
            steps = steps,
            distanceMeters = total,
            durationSeconds = 120.0,
            speedCameras = cameras,
        )
    }

    private fun pointAt(meters: Double): LatLng {
        val fraction = (meters / total).coerceIn(0.0, 1.0)
        return LatLng(
            latitude = start.latitude + (finish.latitude - start.latitude) * fraction,
            longitude = start.longitude,
        )
    }

    @Test
    fun announcesRadarAndShowsGuidanceWithinRange() {
        val camera = SpeedCamera(
            id = 1L,
            latitude = pointAt(300.0).latitude,
            longitude = -3.7,
            speedLimitKmh = 50,
            routeProgressMeters = 300.0,
        )
        val session = NavigationSession(routeWithCameras(listOf(camera)), templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)

        assertEquals(300.0, begin.guidance.radarDistanceMeters!!, 2.0)
        assertEquals(50, begin.guidance.radarSpeedLimitKmh)
        val radarMessage = begin.announcements.singleOrNull { it.phase == VoicePhase.RADAR }
        assertNotNull(radarMessage)
        assertEquals("Radar a 300 metros. Límite 50 km/h.", radarMessage!!.text)
        assertTrue(!radarMessage.flush)
    }

    @Test
    fun announcesRadarOnlyOnceAndHidesAfterPassingIt() {
        val camera = SpeedCamera(
            id = 2L,
            latitude = pointAt(300.0).latitude,
            longitude = -3.7,
            speedLimitKmh = null,
            routeProgressMeters = 300.0,
        )
        val session = NavigationSession(routeWithCameras(listOf(camera)), templates = templates)
        session.begin(start.latitude, start.longitude, 5f)

        val approaching = pointAt(100.0)
        val update = session.update(approaching.latitude, approaching.longitude, 5f)
        assertTrue(update.announcements.none { it.phase == VoicePhase.RADAR })
        assertEquals(200.0, update.guidance.radarDistanceMeters!!, 5.0)
        assertNull(update.guidance.radarSpeedLimitKmh)

        val past = pointAt(400.0)
        val after = session.update(past.latitude, past.longitude, 5f)
        assertNull(after.guidance.radarDistanceMeters)
        assertNull(after.guidance.radarSpeedLimitKmh)
    }

    @Test
    fun announcesWhenEnteringAlertRange() {
        val camera = SpeedCamera(
            id = 3L,
            latitude = pointAt(700.0).latitude,
            longitude = -3.7,
            speedLimitKmh = 80,
            routeProgressMeters = 700.0,
        )
        val session = NavigationSession(routeWithCameras(listOf(camera)), templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f)
        // A más de 650 m no se muestra todavía el aviso.
        assertNull(begin.guidance.radarDistanceMeters)
        assertTrue(begin.announcements.none { it.phase == VoicePhase.RADAR })

        val closer = pointAt(300.0)
        val update = session.update(closer.latitude, closer.longitude, 5f)
        assertEquals(400.0, update.guidance.radarDistanceMeters!!, 10.0)
        assertEquals(80, update.guidance.radarSpeedLimitKmh)
        val message = update.announcements.singleOrNull { it.phase == VoicePhase.RADAR }
        assertNotNull(message)
        assertTrue(message!!.text.startsWith("Radar a 400 metros. Límite 80 km/h."))
    }

    @Test
    fun zoneModeReplacesCamerasWithApproximateDangerZone() {
        val camera = SpeedCamera(
            id = 4L,
            latitude = pointAt(1200.0).latitude,
            longitude = -3.7,
            speedLimitKmh = 80,
            routeProgressMeters = 1200.0,
            type = SpeedCameraType.FIXED,
        )
        val session = NavigationSession(routeWithCameras(listOf(camera)), templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f, RadarAlertMode.ZONE)
        assertNull(begin.guidance.radarDistanceMeters)
        assertNull(begin.guidance.radarType)
        assertNull(begin.guidance.dangerZoneDistanceMeters)
        assertTrue(begin.announcements.none { it.phase == VoicePhase.RADAR })

        val nearing = pointAt(300.0)
        val update = session.update(nearing.latitude, nearing.longitude, 5f, RadarAlertMode.ZONE)
        assertNull(update.guidance.radarDistanceMeters)
        assertEquals(400.0, update.guidance.dangerZoneDistanceMeters!!, 15.0)
        assertEquals(
            "Zona de peligro a 400 metros.",
            update.announcements.single { it.phase == VoicePhase.DANGER_ZONE }.text,
        )

        val inside = pointAt(750.0)
        val active = session.update(inside.latitude, inside.longitude, 5f, RadarAlertMode.ZONE)
        assertTrue(active.guidance.dangerZoneActive)
        assertNull(active.guidance.dangerZoneDistanceMeters)
        assertNull(active.guidance.radarDistanceMeters)
        assertEquals(
            "Entras en una zona de peligro.",
            active.announcements.single { it.phase == VoicePhase.DANGER_ZONE }.text,
        )
    }

    @Test
    fun offModeHidesAllCameraWarnings() {
        val camera = SpeedCamera(
            id = 5L,
            latitude = pointAt(300.0).latitude,
            longitude = -3.7,
            speedLimitKmh = 50,
            routeProgressMeters = 300.0,
        )
        val session = NavigationSession(routeWithCameras(listOf(camera)), templates = templates)
        val begin = session.begin(start.latitude, start.longitude, 5f, RadarAlertMode.OFF)
        assertNull(begin.guidance.radarDistanceMeters)
        assertNull(begin.guidance.dangerZoneDistanceMeters)
        assertFalse(begin.guidance.dangerZoneActive)
        assertTrue(begin.announcements.none { it.phase == VoicePhase.RADAR })
        assertTrue(begin.announcements.none { it.phase == VoicePhase.DANGER_ZONE })
    }

    @Test
    fun voiceUsesImperialUnitsForUnitedStatesVariant() {
        val templatesUs = VoiceTemplates(SpanishVariant.UNITED_STATES)
        assertEquals(
            "Radar a 0,2 millas. Límite 31 mph.",
            templatesUs.radar(300.0, 50),
        )
        assertEquals("Radar a 0,2 millas.", templatesUs.radar(300.0, null))
    }
}
