package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteBarTest {
    private fun route(
        cameras: List<SpeedCamera> = emptyList(),
        zones: List<AverageSpeedZone> = emptyList(),
    ): RouteResult = RouteResult(
        geometry = listOf(LatLng(40.0, -3.7), LatLng(40.05, -3.7)),
        steps = emptyList(),
        distanceMeters = 10_000.0,
        durationSeconds = 600.0,
        speedCameras = cameras,
        averageSpeedZones = zones,
    )

    private fun camera(progress: Double, type: SpeedCameraType?, limit: Int? = null) =
        SpeedCamera(id = 1L, latitude = 40.0, longitude = -3.7, speedLimitKmh = limit, routeProgressMeters = progress, type = type)

    @Test
    fun fullModeListsNextCamerasSortedAndSkipsPassedOnes() {
        val route = route(
            cameras = listOf(
                camera(1500.0, SpeedCameraType.FIXED, 50),
                camera(2500.0, SpeedCameraType.RED_LIGHT),
                camera(200.0, SpeedCameraType.MOBILE, 90),
            ),
        )
        val events = buildRouteBarEvents(route, progressMeters = 1000.0, radarMode = RadarAlertMode.FULL)

        assertEquals(2, events.size)
        assertEquals(RouteBarEventKind.CAMERA, events[0].kind)
        assertEquals(500.0, events[0].distanceMeters, 0.001)
        assertEquals(SpeedCameraType.FIXED, events[0].cameraType)
        assertEquals(50, events[0].speedLimitKmh)
        assertEquals(SpeedCameraType.RED_LIGHT, events[1].cameraType)
        assertNull(events[1].speedLimitKmh)
    }

    @Test
    fun fullModeIncludesActiveAndUpcomingAverageSpeedZones() {
        val route = route(
            zones = listOf(
                AverageSpeedZone(
                    id = "active",
                    path = emptyList(),
                    speedLimitKmh = 80,
                    routeStartMeters = 500.0,
                    routeEndMeters = 2500.0,
                ),
                AverageSpeedZone(
                    id = "upcoming",
                    path = emptyList(),
                    speedLimitKmh = 100,
                    routeStartMeters = 4000.0,
                    routeEndMeters = 6000.0,
                ),
                AverageSpeedZone(
                    id = "passed",
                    path = emptyList(),
                    speedLimitKmh = 50,
                    routeStartMeters = 0.0,
                    routeEndMeters = 500.0,
                ),
            ),
        )
        val events = buildRouteBarEvents(
            route,
            progressMeters = 1000.0,
            radarMode = RadarAlertMode.FULL,
            averageZoneWarnings = true,
        )

        assertEquals(2, events.size)
        assertEquals(RouteBarEventKind.AVERAGE_SPEED_ZONE, events[0].kind)
        assertTrue(events[0].active)
        assertEquals(0.0, events[0].distanceMeters, 0.001)
        assertEquals(80, events[0].speedLimitKmh)
        assertEquals(RouteBarEventKind.AVERAGE_SPEED_ZONE, events[1].kind)
        assertEquals(3000.0, events[1].distanceMeters, 0.001)
        assertEquals(100, events[1].speedLimitKmh)
    }

    @Test
    fun averageZonesCanBeHidden() {
        val route = route(
            zones = listOf(
                AverageSpeedZone(
                    id = "upcoming",
                    path = emptyList(),
                    speedLimitKmh = 100,
                    routeStartMeters = 4000.0,
                    routeEndMeters = 6000.0,
                ),
            ),
        )
        val events = buildRouteBarEvents(
            route,
            progressMeters = 1000.0,
            radarMode = RadarAlertMode.FULL,
            averageZoneWarnings = false,
        )

        assertTrue(events.isEmpty())
    }

    @Test
    fun zoneModeShowsOnlyApproximateDangerZones() {
        val route = route(
            cameras = listOf(
                camera(3000.0, SpeedCameraType.FIXED, 80),
                camera(1000.0, SpeedCameraType.MOBILE, 50),
            ),
            zones = listOf(
                AverageSpeedZone(
                    id = "upcoming",
                    path = emptyList(),
                    speedLimitKmh = 100,
                    routeStartMeters = 4000.0,
                    routeEndMeters = 6000.0,
                ),
            ),
        )
        val events = buildRouteBarEvents(route, progressMeters = 1000.0, radarMode = RadarAlertMode.ZONE)

        assertEquals(2, events.size)
        assertEquals(RouteBarEventKind.DANGER_ZONE, events[0].kind)
        assertEquals(0.0, events[0].distanceMeters, 0.001)
        assertNull(events[0].cameraType)
        assertNull(events[0].speedLimitKmh)
        assertEquals(RouteBarEventKind.DANGER_ZONE, events[1].kind)
        assertEquals(1500.0, events[1].distanceMeters, 0.001)
        assertNull(events[1].cameraType)
        assertNull(events[1].speedLimitKmh)
    }

    @Test
    fun offModeReturnsNothing() {
        val route = route(
            cameras = listOf(camera(3000.0, SpeedCameraType.FIXED, 80)),
            zones = listOf(
                AverageSpeedZone(
                    id = "upcoming",
                    path = emptyList(),
                    speedLimitKmh = 100,
                    routeStartMeters = 4000.0,
                    routeEndMeters = 6000.0,
                ),
            ),
        )
        val events = buildRouteBarEvents(route, progressMeters = 1000.0, radarMode = RadarAlertMode.OFF)

        assertTrue(events.isEmpty())
    }

    @Test
    fun limitsEventCount() {
        val route = route(
            cameras = listOf(
                camera(1500.0, SpeedCameraType.FIXED),
                camera(2000.0, SpeedCameraType.MOBILE),
                camera(2500.0, SpeedCameraType.FIXED),
                camera(3000.0, SpeedCameraType.FIXED),
            ),
        )
        val events = buildRouteBarEvents(
            route,
            progressMeters = 1000.0,
            radarMode = RadarAlertMode.FULL,
            maxEvents = 2,
        )

        assertEquals(2, events.size)
        assertEquals(500.0, events[0].distanceMeters, 0.001)
        assertEquals(1000.0, events[1].distanceMeters, 0.001)
        assertTrue(buildRouteBarEvents(route, 1000.0, RadarAlertMode.FULL, maxEvents = 0).isEmpty())
    }
}
