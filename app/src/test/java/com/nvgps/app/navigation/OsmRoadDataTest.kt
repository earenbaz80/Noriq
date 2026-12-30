package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmRoadDataTest {
    private val start = LatLng(40.0, -3.7)
    private val mid = LatLng(40.0045, -3.7)
    private val finish = LatLng(40.009, -3.7)
    private val firstLeg = haversineMeters(start, mid)
    private val secondLeg = haversineMeters(mid, finish)
    private val total = firstLeg + secondLeg

    private fun route(): RouteResult = RouteResult(
        geometry = listOf(start, mid, finish),
        steps = listOf(
            RouteStep(
                type = 0,
                instruction = "Sal de la calle A.",
                streetName = "Calle A",
                startDistanceMeters = 0.0,
                endDistanceMeters = firstLeg,
                lengthMeters = firstLeg,
                timeSeconds = 60.0,
            ),
            RouteStep(
                type = 12,
                instruction = "Gira a la derecha.",
                streetName = "Calle B",
                startDistanceMeters = firstLeg,
                endDistanceMeters = total,
                lengthMeters = secondLeg,
                timeSeconds = 60.0,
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
    fun parsesSpeedLimits() {
        assertEquals(50, OsmRoadData.parseSpeedLimitKmh("50"))
        assertEquals(30, OsmRoadData.parseSpeedLimitKmh("30 km/h"))
        assertEquals(50, OsmRoadData.parseSpeedLimitKmh("50;30"))
        assertEquals(80, OsmRoadData.parseSpeedLimitKmh("50 mph"))
        assertEquals(30, OsmRoadData.parseSpeedLimitKmh(" 30 "))
        assertNull(OsmRoadData.parseSpeedLimitKmh("signals"))
        assertNull(OsmRoadData.parseSpeedLimitKmh("none"))
        assertNull(OsmRoadData.parseSpeedLimitKmh("unknown"))
        assertNull(OsmRoadData.parseSpeedLimitKmh(""))
        assertNull(OsmRoadData.parseSpeedLimitKmh(null))
    }

    @Test
    fun parsesTurnLanesIntoSpanishHint() {
        assertEquals("izquierda | recto y derecha", OsmRoadData.parseTurnLanes("left|through;right"))
        assertEquals("recto", OsmRoadData.parseTurnLanes("through"))
        assertEquals("cambio de sentido", OsmRoadData.parseTurnLanes("reverse"))
        assertEquals("derecha | recto", OsmRoadData.parseTurnLanes("slight_right;merge_to_right|through"))
        assertNull(OsmRoadData.parseTurnLanes("none"))
        assertNull(OsmRoadData.parseTurnLanes(""))
        assertNull(OsmRoadData.parseTurnLanes(null))
    }

    @Test
    fun formatsSignposts() {
        assertEquals("Graz, Maribor (A9, E57)", OsmRoadData.formatSignpost("Graz;Maribor", "A9;E57", null))
        assertEquals("Centro", OsmRoadData.formatSignpost("Centro", null, null))
        assertEquals("A-1", OsmRoadData.formatSignpost(null, "A-1", null))
        assertNull(OsmRoadData.formatSignpost(null, null, null))
    }

    @Test
    fun appliesOsmRoadDataAndCamerasToRoute() {
        val wayA = OsmWay(
            id = 1L,
            tags = mapOf(
                "highway" to "primary",
                "maxspeed" to "50",
                "turn:lanes" to "left|through;right",
                "destination" to "Centro",
            ),
            nodes = listOf(start, LatLng(40.00225, -3.7), mid),
        )
        val wayB = OsmWay(
            id = 2L,
            tags = mapOf(
                "highway" to "secondary",
                "maxspeed" to "80",
                "destination:ref" to "N-1",
            ),
            nodes = listOf(mid, LatLng(40.00675, -3.7), finish),
        )
        val camera = SpeedCamera(
            id = 501L,
            latitude = 40.00225,
            longitude = -3.7,
        )
        val farCamera = SpeedCamera(
            id = 502L,
            latitude = 40.05,
            longitude = -3.7,
        )
        val junction = OsmJunction(
            id = 601L,
            latitude = mid.latitude,
            longitude = mid.longitude,
            ref = "12",
            name = "Centro",
        )
        val result = OsmRoadData.apply(
            route(),
            OsmRoadResponse(
                ways = listOf(wayA, wayB),
                cameras = listOf(camera, farCamera),
                junctions = listOf(junction),
            ),
        )

        assertEquals(50, result.steps[0].speedLimitKmh)
        assertNull(result.steps[0].laneHint)
        assertEquals(80, result.steps[1].speedLimitKmh)
        assertEquals("izquierda | recto y derecha", result.steps[1].laneHint)
        assertEquals("Salida 12 · Centro", result.steps[1].signpost)
        assertNull(result.steps[2].speedLimitKmh)
        assertNull(result.steps[2].laneHint)
        assertNull(result.steps[2].signpost)

        assertEquals(1, result.speedCameras.size)
        val appliedCamera = result.speedCameras.single()
        assertEquals(501L, appliedCamera.id)
        assertEquals(50, appliedCamera.speedLimitKmh)
        assertEquals(firstLeg / 2.0, appliedCamera.routeProgressMeters, 25.0)
        assertTrue(appliedCamera.routeProgressMeters < firstLeg)
    }

    @Test
    fun keepsValhallaDataWhenAlreadyPresent() {
        val base = route().copy(
            steps = route().steps.mapIndexed { index, step ->
                if (index == 0) step.copy(speedLimitKmh = 30, laneHint = "recto") else step
            },
        )
        val wayA = OsmWay(
            id = 1L,
            tags = mapOf("highway" to "primary", "maxspeed" to "50", "turn:lanes" to "left|right"),
            nodes = listOf(start, mid),
        )
        val wayB = OsmWay(
            id = 2L,
            tags = mapOf("highway" to "secondary", "maxspeed" to "80", "turn:lanes" to "left|right"),
            nodes = listOf(mid, finish),
        )
        val result = OsmRoadData.apply(
            base,
            OsmRoadResponse(ways = listOf(wayA, wayB)),
        )
        assertEquals(30, result.steps[0].speedLimitKmh)
        assertEquals("recto", result.steps[0].laneHint)
        assertEquals(80, result.steps[1].speedLimitKmh)
        assertEquals("izquierda | derecha", result.steps[1].laneHint)
    }

    @Test
    fun appliesTrafficSignalsNearRoute() {
        val data = OsmRoadResponse(
            signals = listOf(
                TrafficSignal(id = 701L, latitude = 40.00225, longitude = -3.7),
                TrafficSignal(id = 702L, latitude = 40.05, longitude = -3.7),
            ),
        )
        val result = OsmRoadData.apply(route(), data)
        assertEquals(1, result.trafficSignals.size)
        assertEquals(701L, result.trafficSignals.single().id)
    }

    @Test
    fun buildsZoneQueryForSpeedLimitsAndCameras() {
        val query = OsmRoadData.buildRoadQueryForBounds(40.0, -3.8, 40.1, -3.6)
        assertTrue(query.contains("way[\"highway\"][\"maxspeed\"](40.0,-3.8,40.1,-3.6)"))
        assertTrue(query.contains("node[\"highway\"=\"speed_camera\"](40.0,-3.8,40.1,-3.6)"))
        assertFalse(query.contains("traffic_signals"))
    }

    @Test
    fun mergeResponsesPrefersOnlineDataAndKeepsStoredExtras() {
        val onlineWay = OsmWay(
            id = 1L,
            tags = mapOf("highway" to "primary", "maxspeed" to "50", "turn:lanes" to "left|right"),
            nodes = listOf(start, mid),
        )
        val storedWay = OsmWay(
            id = 1L,
            tags = mapOf("highway" to "road", "maxspeed:forward" to "50"),
            nodes = listOf(start, mid),
        )
        val storedOnlyWay = OsmWay(
            id = 2L,
            tags = mapOf("highway" to "road", "maxspeed:forward" to "80"),
            nodes = listOf(mid, finish),
        )
        val merged = OsmRoadData.mergeResponses(
            primary = OsmRoadResponse(ways = listOf(onlineWay)),
            fallback = OsmRoadResponse(
                ways = listOf(storedWay, storedOnlyWay),
                cameras = listOf(SpeedCamera(501L, 40.00225, -3.7)),
            ),
        )

        assertEquals(2, merged.ways.size)
        assertEquals("left|right", merged.ways.first { it.id == 1L }.tags["turn:lanes"])
        assertEquals(1, merged.cameras.size)
    }

    @Test
    fun buildsQueryWithRouteBoxes() {
        val query = OsmRoadData.buildRoadQuery(route())
        assertTrue(query != null)
        assertTrue(query!!.contains("node[\"highway\"=\"speed_camera\"]"))
        assertTrue(query.contains("node[\"highway\"=\"traffic_signals\"]"))
        assertTrue(query.contains("way[\"highway\"][\"maxspeed\"]"))
        assertTrue(query.contains("way[\"highway\"][\"turn:lanes\"]"))
        assertTrue(query.contains("out tags geom;"))
        assertFalse(query.contains("around:"))
    }
}
