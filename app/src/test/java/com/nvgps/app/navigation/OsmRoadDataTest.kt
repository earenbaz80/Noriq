package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
                type = 10,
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
    fun parsesTurnLanesIntoVisualGuideWithRecommendedLane() {
        val right = OsmRoadData.parseLaneGuide("left|through;right", 10)!!
        assertEquals(2, right.lanes.size)
        assertEquals(listOf(LaneDirection.LEFT), right.lanes[0].arrows)
        assertEquals(listOf(LaneDirection.THROUGH, LaneDirection.RIGHT), right.lanes[1].arrows)
        assertEquals(1, right.recommendedIndex)

        val left = OsmRoadData.parseLaneGuide("left|through;right", 15)!!
        assertEquals(0, left.recommendedIndex)

        val straight = OsmRoadData.parseLaneGuide("left|through|through;right", 22)!!
        assertEquals(1, straight.recommendedIndex)

        val lanesWithNone = OsmRoadData.parseLaneGuide("none|through|right", 10)!!
        assertEquals(3, lanesWithNone.lanes.size)
        assertTrue(lanesWithNone.lanes[0].arrows.isEmpty())
        assertEquals(2, lanesWithNone.recommendedIndex)

        val detailed = OsmRoadData.parseLaneGuide("slight_right;merge_to_right|through", 10)!!
        assertEquals(
            listOf(LaneDirection.SLIGHT_RIGHT, LaneDirection.MERGE_RIGHT),
            detailed.lanes[0].arrows,
        )
        assertEquals(0, detailed.recommendedIndex)

        assertNull(OsmRoadData.parseLaneGuide("none", 10))
        assertNull(OsmRoadData.parseLaneGuide("", 10))
        assertNull(OsmRoadData.parseLaneGuide(null, 10))
        assertNull(OsmRoadData.parseLaneGuide("left|right", 12)?.recommendedIndex)
    }

    @Test
    fun handlesTurnLanesEdgeCases() {
        val trimmed = OsmRoadData.parseLaneGuide(" left | through ; RIGHT |", 10)!!
        assertEquals(2, trimmed.lanes.size)
        assertEquals(listOf(LaneDirection.LEFT), trimmed.lanes[0].arrows)
        assertEquals(listOf(LaneDirection.THROUGH, LaneDirection.RIGHT), trimmed.lanes[1].arrows)
        assertEquals(1, trimmed.recommendedIndex)

        val leadingEmpty = OsmRoadData.parseLaneGuide("|through|right", 10)!!
        assertEquals(3, leadingEmpty.lanes.size)
        assertTrue(leadingEmpty.lanes[0].arrows.isEmpty())
        assertEquals(2, leadingEmpty.recommendedIndex)

        val mergeOnly = OsmRoadData.parseLaneGuide("through|merge_to_right", 10)!!
        assertNull(mergeOnly.recommendedIndex)

        val unknown = OsmRoadData.parseLaneGuide("left;foo|through", 15)!!
        assertEquals(listOf(LaneDirection.LEFT), unknown.lanes[0].arrows)
        assertEquals(0, unknown.recommendedIndex)

        val wide = OsmRoadData.parseLaneGuide(
            "left|through|through|through|through|through|through|through|right",
            10,
        )!!
        assertEquals(8, wide.lanes.size)
        assertEquals(7, wide.recommendedIndex)
        assertEquals(listOf(LaneDirection.RIGHT), wide.lanes[7].arrows)

        val uturn = OsmRoadData.parseLaneGuide("left|reverse", 12)!!
        assertEquals(1, uturn.recommendedIndex)

        assertNull(OsmRoadData.parseLaneGuide("none|none", 10))
        assertEquals("izquierda | recto y derecha", OsmRoadData.parseTurnLanes(" left | through ; RIGHT |"))
        assertEquals(
            "izquierda | recto | derecha | izquierda",
            OsmRoadData.parseTurnLanes("left|none|through|right|left"),
        )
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
        assertNull(result.steps[0].laneGuide)
        assertEquals(80, result.steps[1].speedLimitKmh)
        assertEquals("izquierda | recto y derecha", result.steps[1].laneHint)
        val laneGuide = result.steps[1].laneGuide
        assertNotNull(laneGuide)
        assertEquals(2, laneGuide!!.lanes.size)
        assertEquals(listOf(LaneDirection.LEFT), laneGuide.lanes[0].arrows)
        assertEquals(listOf(LaneDirection.THROUGH, LaneDirection.RIGHT), laneGuide.lanes[1].arrows)
        assertEquals(1, laneGuide.recommendedIndex)
        assertEquals("Salida 12 · Centro", result.steps[1].signpost)
        assertNull(result.steps[2].speedLimitKmh)
        assertNull(result.steps[2].laneHint)
        assertNull(result.steps[2].laneGuide)
        assertNull(result.steps[2].signpost)

        assertEquals(1, result.speedCameras.size)
        val appliedCamera = result.speedCameras.single()
        assertEquals(501L, appliedCamera.id)
        assertEquals(50, appliedCamera.speedLimitKmh)
        assertEquals(firstLeg / 2.0, appliedCamera.routeProgressMeters, 25.0)
        assertTrue(appliedCamera.routeProgressMeters < firstLeg)
    }

    @Test
    fun buildsSpeedLimitSignsForChangesInsideOneStep() {
        val base = route()
        val singleStep = base.copy(
            steps = listOf(
                RouteStep(
                    type = 0,
                    instruction = "Sigue por la calle A y luego por la calle B.",
                    streetName = "Calle A",
                    startDistanceMeters = 0.0,
                    endDistanceMeters = total,
                    lengthMeters = total,
                    timeSeconds = 120.0,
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
        )
        val wayA = OsmWay(
            id = 1L,
            tags = mapOf("highway" to "primary", "maxspeed" to "50"),
            nodes = listOf(start, LatLng(40.00225, -3.7), mid),
        )
        val wayB = OsmWay(
            id = 2L,
            tags = mapOf("highway" to "secondary", "maxspeed" to "80"),
            nodes = listOf(mid, LatLng(40.00675, -3.7), finish),
        )
        val result = OsmRoadData.apply(singleStep, OsmRoadResponse(ways = listOf(wayA, wayB)))

        assertEquals(listOf(50, 80), result.speedLimitSigns.map { it.speedLimitKmh })
        assertEquals(0.0, result.speedLimitSigns[0].routeProgressMeters, 5.0)
        assertEquals(firstLeg, result.speedLimitSigns[1].routeProgressMeters, 10.0)
    }

    @Test
    fun ignoresNearbyParallelWayWhenBuildingSpeedLimitSigns() {
        val base = route()
        val singleStep = base.copy(
            steps = listOf(
                RouteStep(
                    type = 0,
                    instruction = "Sigue recto.",
                    streetName = "Calle A",
                    startDistanceMeters = 0.0,
                    endDistanceMeters = total,
                    lengthMeters = total,
                    timeSeconds = 120.0,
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
        )
        val routeWay = OsmWay(
            id = 1L,
            tags = mapOf("highway" to "primary", "maxspeed" to "50"),
            nodes = listOf(start, mid, finish),
        )
        // Vía paralela a unos 8 m de la ruta: no debe crear una señal falsa.
        val parallelWay = OsmWay(
            id = 2L,
            tags = mapOf("highway" to "residential", "maxspeed" to "30"),
            nodes = listOf(
                LatLng(40.0, -3.69990),
                LatLng(40.0045, -3.69990),
                LatLng(40.009, -3.69990),
            ),
        )
        val result = OsmRoadData.apply(singleStep, OsmRoadResponse(ways = listOf(routeWay, parallelWay)))

        assertEquals(listOf(50), result.speedLimitSigns.map { it.speedLimitKmh })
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
        assertTrue(query.contains("node[\"highway\"=\"traffic_signals\"](40.0,-3.8,40.1,-3.6)"))
        assertTrue(query.contains("node[\"highway\"=\"speed_camera\"](40.0,-3.8,40.1,-3.6)"))
        assertTrue(query.contains("node[\"highway\"=\"traffic_signals\"][\"enforcement\"](40.0,-3.8,40.1,-3.6)"))
        assertTrue(query.contains("node[\"highway\"=\"traffic_signals\"][\"speed_camera\"](40.0,-3.8,40.1,-3.6)"))
        assertTrue(query.contains("node[\"enforcement\"~"))
        assertTrue(query.contains("mobile_speed_camera"))
        assertTrue(query.contains("red_light"))
        assertTrue(query.contains("node[\"speed_camera\"]"))
        assertTrue(query.contains("way[\"enforcement\"=\"average_speed\"](40.0,-3.8,40.1,-3.6)"))
        assertTrue(query.contains("rel[\"type\"=\"enforcement\"][\"enforcement\"~"))
        assertTrue(query.contains("red light"))
        assertTrue(query.contains("bus_lane"))
        assertTrue(query.contains("restricted_area"))
        assertTrue(query.contains("out body geom;"))
        // Los pasos de peatones son solo para el mapa, no para las zonas descargadas.
        assertFalse(query.contains("crossing"))
    }

    @Test
    fun parsesTrafficSignsAndMergesThem() {
        val body = """{"elements":[
            {"type":"node","id":11,"lat":40.001,"lon":-3.7,"tags":{"highway":"stop"}},
            {"type":"node","id":12,"lat":40.002,"lon":-3.7,"tags":{"highway":"give_way"}},
            {"type":"node","id":13,"lat":40.003,"lon":-3.7,"tags":{"highway":"crossing"}},
            {"type":"node","id":14,"lat":40.004,"lon":-3.7,"tags":{"highway":"traffic_signals"}}
        ]}"""
        val parsed = OsmRoadData.parseResponse(body)
        assertEquals(2, parsed.trafficSigns.size)
        val stop = parsed.trafficSigns.first { it.id == 11L }
        assertEquals(TrafficSignKind.STOP, stop.kind)
        assertEquals(40.001, stop.latitude, 1e-9)
        val giveWay = parsed.trafficSigns.first { it.id == 12L }
        assertEquals(TrafficSignKind.GIVE_WAY, giveWay.kind)
        assertEquals(1, parsed.crossings.size)
        assertEquals(1, parsed.signals.size)

        val merged = OsmRoadData.mergeResponses(
            primary = OsmRoadResponse(
                trafficSigns = listOf(TrafficSign(11L, 40.0, -3.7, TrafficSignKind.STOP)),
            ),
            fallback = OsmRoadResponse(
                trafficSigns = listOf(
                    TrafficSign(11L, 39.9, -3.8, TrafficSignKind.STOP),
                    TrafficSign(21L, 40.1, -3.6, TrafficSignKind.GIVE_WAY),
                ),
            ),
        )
        assertEquals(listOf(11L, 21L), merged.trafficSigns.map { it.id })
        assertEquals(40.0, merged.trafficSigns.first().latitude, 1e-9)

        val routeQuery = OsmRoadData.buildRoadQuery(route())!!
        assertTrue(routeQuery.contains("node[\"highway\"=\"stop\"]"))
        assertTrue(routeQuery.contains("node[\"highway\"=\"give_way\"]"))
        val zoneQuery = OsmRoadData.buildRoadQueryForBounds(40.0, -3.8, 40.1, -3.6)
        assertTrue(zoneQuery.contains("node[\"highway\"=\"stop\"]"))
        assertTrue(zoneQuery.contains("node[\"highway\"=\"give_way\"]"))
    }

    @Test
    fun mergeResponsesKeepsCrossingsFromBothSources() {
        val merged = OsmRoadData.mergeResponses(
            primary = OsmRoadResponse(crossings = listOf(OsmCrossing(1L, 40.0, -3.7))),
            fallback = OsmRoadResponse(
                crossings = listOf(
                    OsmCrossing(1L, 39.9, -3.8),
                    OsmCrossing(2L, 40.1, -3.6),
                ),
            ),
        )
        assertEquals(listOf(1L, 2L), merged.crossings.map { it.id })
        assertEquals(40.0, merged.crossings.first().latitude, 1e-9)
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
        assertTrue(query.contains("way[\"enforcement\"=\"average_speed\"]"))
        assertTrue(query.contains("node[\"enforcement\"~"))
        assertTrue(query.contains("node[\"speed_camera\"]"))
        assertTrue(query.contains("rel[\"type\"=\"enforcement\"][\"enforcement\"~"))
        assertTrue(query.contains("mobile_speed_camera"))
        assertTrue(query.contains("red_light"))
        assertTrue(query.contains("out body geom;"))
        assertFalse(query.contains("around:"))
        assertFalse(query.contains("crossing"))
    }

    @Test
    fun buildsLightLimitsQueryForSpeedLimitsAndCrossings() {
        val query = OsmRoadData.buildLimitsQuery(route())
        assertNotNull(query)
        assertTrue(query!!.contains("[out:json][timeout:5]"))
        assertTrue(query.contains("way[\"highway\"][\"maxspeed\"]"))
        assertTrue(query.contains("node[\"highway\"=\"crossing\"]"))
        assertTrue(query.contains("node[\"footway\"=\"crossing\"]"))
        assertFalse(query.contains("turn:lanes"))
        assertFalse(query.contains("speed_camera"))
        assertFalse(query.contains("traffic_signals"))
        assertFalse(query.contains("average_speed"))
    }

    @Test
    fun buildsHeavyDetailsQueryWithoutLimits() {
        val query = OsmRoadData.buildDetailsQuery(route())
        assertNotNull(query)
        assertTrue(query!!.contains("[out:json][timeout:8]"))
        assertTrue(query.contains("way[\"highway\"][\"turn:lanes\"]"))
        assertTrue(query.contains("way[\"highway\"][\"destination\"]"))
        assertTrue(query.contains("node[\"highway\"=\"speed_camera\"]"))
        assertTrue(query.contains("node[\"highway\"=\"traffic_signals\"]"))
        assertTrue(query.contains("way[\"enforcement\"=\"average_speed\"]"))
        assertFalse(query.contains("way[\"highway\"][\"maxspeed\"]"))
        assertFalse(query.contains("around:"))
    }

    @Test
    fun parsesCameraTypesFromOsmTags() {
        assertEquals(
            SpeedCameraType.FIXED,
            OsmRoadData.parseCameraType(mapOf("highway" to "speed_camera")),
        )
        assertEquals(
            SpeedCameraType.MOBILE,
            OsmRoadData.parseCameraType(mapOf("highway" to "speed_camera", "speed_camera" to "mobile")),
        )
        assertEquals(
            SpeedCameraType.MOBILE,
            OsmRoadData.parseCameraType(
                mapOf("highway" to "speed_camera", "enforcement" to "mobile_speed_camera"),
            ),
        )
        assertEquals(
            SpeedCameraType.MOBILE,
            OsmRoadData.parseCameraType(mapOf("enforcement" to "mobile_speed_camera")),
        )
        assertEquals(
            SpeedCameraType.FIXED,
            OsmRoadData.parseCameraType(mapOf("speed_camera:type" to "fixed_trap")),
        )
        assertEquals(
            SpeedCameraType.FIXED,
            OsmRoadData.parseCameraType(mapOf("highway" to "speed_camera", "enforcement" to "maxspeed")),
        )
        assertEquals(
            SpeedCameraType.FIXED,
            OsmRoadData.parseCameraType(mapOf("type" to "enforcement", "enforcement" to "maxspeed")),
        )
        assertEquals(
            SpeedCameraType.RED_LIGHT,
            OsmRoadData.parseCameraType(mapOf("enforcement" to "traffic_signals")),
        )
        assertEquals(
            SpeedCameraType.RED_LIGHT,
            OsmRoadData.parseCameraType(
                mapOf("highway" to "traffic_signals", "enforcement" to "red_light_camera"),
            ),
        )
        assertEquals(
            SpeedCameraType.RED_LIGHT,
            OsmRoadData.parseCameraType(
                mapOf("highway" to "traffic_signals", "speed_camera" to "traffic signals"),
            ),
        )
        assertEquals(
            SpeedCameraType.FIXED_RED_LIGHT,
            OsmRoadData.parseCameraType(mapOf("enforcement" to "traffic_signals;maxspeed")),
        )
        assertEquals(
            SpeedCameraType.FIXED_RED_LIGHT,
            OsmRoadData.parseCameraType(
                mapOf("highway" to "speed_camera", "enforcement" to "red_light"),
            ),
        )
        assertEquals(
            SpeedCameraType.FIXED_RED_LIGHT,
            OsmRoadData.parseCameraType(
                mapOf("highway" to "traffic_signals", "enforcement" to "red_light", "speed_camera" to "yes"),
            ),
        )
        assertEquals(
            SpeedCameraType.RESTRICTED,
            OsmRoadData.parseCameraType(mapOf("enforcement" to "access")),
        )
        assertEquals(
            SpeedCameraType.RESTRICTED,
            OsmRoadData.parseCameraType(mapOf("enforcement" to "bus_lane")),
        )
        assertNull(OsmRoadData.parseCameraType(mapOf("enforcement" to "toll")))
        assertEquals(
            SpeedCameraType.AVERAGE_SPEED,
            OsmRoadData.parseCameraType(mapOf("speed_camera" to "SPECS")),
        )
        assertEquals(
            SpeedCameraType.AVERAGE_SPEED,
            OsmRoadData.parseCameraType(mapOf("speed_camera:type" to "average_speed")),
        )
        assertNull(OsmRoadData.parseCameraType(mapOf("highway" to "traffic_signals")))
    }

    @Test
    fun buildsCamerasFromCameraNodesAndEnforcementRelations() {
        val redLightNode = OsmRoadData.speedCameraFromNode(
            id = 801L,
            latitude = 40.00225,
            longitude = -3.7,
            tags = mapOf(
                "highway" to "traffic_signals",
                "enforcement" to "red_light_camera",
                "maxspeed" to "50",
            ),
        )
        assertNotNull(redLightNode)
        assertEquals(SpeedCameraType.RED_LIGHT, redLightNode!!.type)
        assertEquals(50, redLightNode.speedLimitKmh)

        assertNull(
            OsmRoadData.speedCameraFromNode(
                id = 802L,
                latitude = 40.00225,
                longitude = -3.7,
                tags = mapOf("highway" to "traffic_signals"),
            ),
        )

        val mobileNode = OsmRoadData.speedCameraFromNode(
            id = 803L,
            latitude = 40.0025,
            longitude = -3.7,
            tags = mapOf("highway" to "speed_camera", "enforcement" to "mobile_speed_camera"),
        )
        assertNotNull(mobileNode)
        assertEquals(SpeedCameraType.MOBILE, mobileNode!!.type)

        val standaloneMobile = OsmRoadData.speedCameraFromNode(
            id = 804L,
            latitude = 40.0026,
            longitude = -3.7,
            tags = mapOf("enforcement" to "mobile_speed_camera"),
        )
        assertNotNull(standaloneMobile)
        assertEquals(SpeedCameraType.MOBILE, standaloneMobile!!.type)

        val device = OsmRoadData.EnforcementMember(
            type = "node",
            role = "device",
            point = LatLng(40.00225, -3.7),
            id = 900L,
        )
        val from = OsmRoadData.EnforcementMember(
            type = "node",
            role = "from",
            point = LatLng(40.0018, -3.7),
            id = 901L,
        )
        val redLightRelation = OsmRoadData.buildEnforcementCameras(
            relationId = 40L,
            tags = mapOf("type" to "enforcement", "enforcement" to "traffic_signals"),
            members = listOf(device, from),
        )
        assertEquals(1, redLightRelation.size)
        val redLightCamera = redLightRelation.single()
        assertEquals(900L, redLightCamera.id)
        assertEquals(SpeedCameraType.RED_LIGHT, redLightCamera.type)
        assertEquals(40.00225, redLightCamera.latitude, 1e-6)

        val fixedRelation = OsmRoadData.buildEnforcementCameras(
            relationId = 41L,
            tags = mapOf("type" to "enforcement", "enforcement" to "maxspeed", "maxspeed" to "60"),
            members = listOf(device),
        ).single()
        assertEquals(SpeedCameraType.FIXED, fixedRelation.type)
        assertEquals(60, fixedRelation.speedLimitKmh)

        val mobileRelation = OsmRoadData.buildEnforcementCameras(
            relationId = 42L,
            tags = mapOf("type" to "enforcement", "enforcement" to "mobile_speed_camera"),
            members = listOf(device),
        ).single()
        assertEquals(SpeedCameraType.MOBILE, mobileRelation.type)

        assertTrue(
            OsmRoadData.buildEnforcementCameras(
                relationId = 43L,
                tags = mapOf("type" to "enforcement", "enforcement" to "average_speed"),
                members = listOf(device),
            ).isEmpty(),
        )
    }

    @Test
    fun buildsAverageSpeedZonesFromWayTagsAndRelationMembers() {
        val wayZone = OsmRoadData.averageSpeedZoneForWay(
            id = 20L,
            tags = mapOf("enforcement" to "average_speed", "maxspeed" to "70"),
            nodes = listOf(LatLng(40.001, -3.7), LatLng(40.002, -3.7)),
        )
        assertNotNull(wayZone)
        assertEquals(70, wayZone!!.speedLimitKmh)
        assertFalse(wayZone.directional)
        assertEquals("w20", wayZone.id)
        assertNull(
            OsmRoadData.averageSpeedZoneForWay(
                id = 21L,
                tags = mapOf("maxspeed" to "50"),
                nodes = listOf(LatLng(40.001, -3.7), LatLng(40.002, -3.7)),
            ),
        )

        val from = LatLng(40.003, -3.7)
        val mid = LatLng(40.004, -3.7)
        val to = LatLng(40.005, -3.7)
        val relationZone = OsmRoadData.buildAverageSpeedZone(
            id = 30L,
            tags = mapOf(
                "type" to "enforcement",
                "enforcement" to "average_speed",
                "maxspeed" to "60",
            ),
            members = listOf(
                OsmRoadData.EnforcementMember("node", role = "from", point = from),
                // Vías desordenadas y en sentido inverso: chainWays debe unirlas y orientarlas.
                OsmRoadData.EnforcementMember("way", role = "section", geometry = listOf(to, mid)),
                OsmRoadData.EnforcementMember("way", role = "section", geometry = listOf(mid, from)),
                OsmRoadData.EnforcementMember("node", role = "to", point = to),
            ),
        )
        assertNotNull(relationZone)
        assertEquals(60, relationZone!!.speedLimitKmh)
        assertTrue(relationZone.directional)
        assertEquals("r30", relationZone.id)
        assertEquals(40.003, relationZone.path.first().latitude, 1e-6)
        assertEquals(40.005, relationZone.path.last().latitude, 1e-6)
        assertEquals(3, relationZone.path.size)
    }

    @Test
    fun appliesAverageSpeedZoneToRouteAndChecksDirection() {
        val zonePath = listOf(LatLng(40.002, -3.7), LatLng(40.007, -3.7))
        val result = OsmRoadData.apply(
            route(),
            OsmRoadResponse(
                averageSpeedZones = listOf(
                    AverageSpeedZone("r1", zonePath, speedLimitKmh = 60, directional = true),
                ),
            ),
        )
        val applied = result.averageSpeedZones.single()
        assertEquals(60, applied.speedLimitKmh)
        assertTrue(applied.routeStartMeters!! < applied.routeEndMeters!!)

        val reversed = OsmRoadData.apply(
            route(),
            OsmRoadResponse(
                averageSpeedZones = listOf(
                    AverageSpeedZone("r2", zonePath.reversed(), speedLimitKmh = 60, directional = true),
                ),
            ),
        )
        assertTrue(reversed.averageSpeedZones.isEmpty())
    }
}
