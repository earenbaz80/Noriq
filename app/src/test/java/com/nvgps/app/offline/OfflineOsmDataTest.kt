package com.nvgps.app.offline

import com.nvgps.app.navigation.AverageSpeedZone
import com.nvgps.app.navigation.GpxCodec
import com.nvgps.app.navigation.GpxTrack
import com.nvgps.app.navigation.LatLng
import com.nvgps.app.navigation.NavigationSession
import com.nvgps.app.navigation.OsmRoadData
import com.nvgps.app.navigation.OsmRoadResponse
import com.nvgps.app.navigation.OsmWay
import com.nvgps.app.navigation.RouteResult
import com.nvgps.app.navigation.RouteStep
import com.nvgps.app.navigation.SpeedCamera
import com.nvgps.app.navigation.SpeedCameraType
import com.nvgps.app.navigation.TrafficSignal
import com.nvgps.app.navigation.haversineMeters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineOsmDataTest {
    private val start = LatLng(40.0, -3.7)
    private val mid = LatLng(40.0045, -3.7)
    private val finish = LatLng(40.009, -3.7)

    @Test
    fun encodesAndDecodesWaysAndCameras() {
        val data = OfflineOsmData(
            ways = listOf(
                OfflineSpeedWay(
                    id = 11L,
                    nodes = listOf(start, mid),
                    forwardLimitKmh = 50,
                    backwardLimitKmh = 30,
                ),
                OfflineSpeedWay(
                    id = 12L,
                    nodes = listOf(mid, finish),
                    forwardLimitKmh = null,
                    backwardLimitKmh = 80,
                ),
            ),
            cameras = listOf(
                SpeedCamera(501L, 40.002, -3.7, "Radar A-1", 50),
                SpeedCamera(502L, 40.006, -3.7, null, null),
            ),
        )

        val decoded = OfflineOsmCodec.decode(OfflineOsmCodec.encode(data))

        assertNotNull(decoded)
        assertEquals(data.ways, decoded!!.ways)
        assertEquals(data.cameras, decoded.cameras)
    }

    @Test
    fun encodesAndDecodesTrafficSignals() {
        val data = OfflineOsmData(
            signals = listOf(
                TrafficSignal(701L, 40.002, -3.7),
                TrafficSignal(702L, 40.006, -3.7),
            ),
        )
        val decoded = OfflineOsmCodec.decode(OfflineOsmCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data.signals, decoded!!.signals)

        val stored = OfflineOsmData.fromOsmResponse(
            OsmRoadResponse(
                signals = listOf(
                    TrafficSignal(701L, 40.002, -3.7),
                    TrafficSignal(0L, 40.003, -3.7),
                    TrafficSignal(703L, 200.0, -3.7),
                ),
            ),
        )
        assertEquals(listOf(701L), stored.signals.map { it.id })
        assertEquals(701L, stored.toOsmRoadResponse().signals.single().id)
    }

    @Test
    fun decodeRejectsInvalidHeaderAndSkipsBrokenLines() {
        assertNull(OfflineOsmCodec.decode(""))
        assertNull(OfflineOsmCodec.decode("otro-formato\n"))
        val text = buildString {
            append("NoriqOfflineOsm/1\n")
            append("W\tmalo\n")
            append("C\t10\t40.0\t-3.7\t50\t-\n")
            append("W\t20\t40.0,-3.7;40.01,-3.7\t60\t-\n")
        }
        val decoded = OfflineOsmCodec.decode(text)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.cameras.size)
        assertEquals(1, decoded.ways.size)
        assertEquals(60, decoded.ways.single().forwardLimitKmh)
        assertNull(decoded.cameras.single().type)
    }

    @Test
    fun encodesAndDecodesCameraTypesAndAverageSpeedZones() {
        val data = OfflineOsmData(
            cameras = listOf(
                SpeedCamera(
                    id = 501L,
                    latitude = 40.002,
                    longitude = -3.7,
                    name = "Radar fijo",
                    speedLimitKmh = 50,
                    type = SpeedCameraType.FIXED,
                ),
                SpeedCamera(
                    id = 502L,
                    latitude = 40.006,
                    longitude = -3.7,
                    type = SpeedCameraType.RED_LIGHT,
                ),
            ),
            zones = listOf(
                AverageSpeedZone(
                    id = "r77",
                    path = listOf(start, mid, finish),
                    speedLimitKmh = 60,
                    directional = true,
                ),
                AverageSpeedZone(
                    id = "w88",
                    path = listOf(mid, finish),
                    directional = false,
                ),
            ),
        )

        val decoded = OfflineOsmCodec.decode(OfflineOsmCodec.encode(data))

        assertNotNull(decoded)
        assertEquals(data.cameras, decoded!!.cameras)
        assertEquals(data.zones, decoded.zones)
    }

    @Test
    fun filtersResponseToSpeedWaysAndResolvesDirectionalLimits() {
        val response = OsmRoadResponse(
            ways = listOf(
                OsmWay(
                    id = 1L,
                    tags = mapOf(
                        "highway" to "primary",
                        "maxspeed" to "50",
                        "maxspeed:forward" to "60",
                    ),
                    nodes = listOf(start, mid),
                ),
                OsmWay(
                    id = 2L,
                    tags = mapOf("highway" to "residential", "maxspeed" to "30"),
                    nodes = listOf(mid, finish),
                ),
                OsmWay(
                    id = 3L,
                    tags = mapOf("highway" to "service", "maxspeed" to "none"),
                    nodes = listOf(start, finish),
                ),
            ),
            cameras = listOf(
                SpeedCamera(5L, 40.002, -3.7, "Radar", 50),
                SpeedCamera(0L, 40.003, -3.7, null, null),
            ),
        )

        val offline = OfflineOsmData.fromOsmResponse(response)

        assertEquals(2, offline.ways.size)
        assertEquals(60, offline.ways[0].forwardLimitKmh)
        assertEquals(50, offline.ways[0].backwardLimitKmh)
        assertEquals(30, offline.ways[1].forwardLimitKmh)
        assertEquals(30, offline.ways[1].backwardLimitKmh)
        assertEquals(1, offline.cameras.size)
    }

    @Test
    fun storedZoneKeepsRedLightCameraTypeForMatching() {
        val response = OsmRoadResponse(
            cameras = listOf(
                SpeedCamera(
                    id = 77L,
                    latitude = 40.00225,
                    longitude = -3.7,
                    name = "Cámara de semáforo",
                    speedLimitKmh = 50,
                    type = SpeedCameraType.RED_LIGHT,
                ),
            ),
        )
        val stored = OfflineOsmData.fromOsmResponse(response)

        assertEquals(SpeedCameraType.RED_LIGHT, stored.cameras.single().type)
        val result = OsmRoadData.apply(route(), stored.toOsmRoadResponse())
        assertEquals(1, result.speedCameras.size)
        assertEquals(SpeedCameraType.RED_LIGHT, result.speedCameras.single().type)
    }

    @Test
    fun mergesZonesWithoutDuplicatingWaysOrCameras() {
        val camera = SpeedCamera(501L, 40.002, -3.7, "Radar", 50)
        val first = OfflineOsmData(
            ways = listOf(OfflineSpeedWay(1L, listOf(start, mid), 50, 50)),
            cameras = listOf(camera),
        )
        val second = OfflineOsmData(
            ways = listOf(
                OfflineSpeedWay(1L, listOf(start, mid), 50, 50),
                OfflineSpeedWay(2L, listOf(mid, finish), 80, 80),
            ),
            cameras = listOf(camera, SpeedCamera(502L, 40.006, -3.7, null, null)),
        )

        val merged = OfflineOsmData.merge(listOf(first, second))

        assertEquals(listOf(1L, 2L), merged.ways.map { it.id })
        assertEquals(listOf(501L, 502L), merged.cameras.map { it.id })
    }

    @Test
    fun selectsZonesThatContainPartOfTheRoute() {
        val near = OfflineZone(
            id = "cerca",
            name = "Cerca",
            centerLat = 40.0,
            centerLon = -3.7,
            radiusKm = 5.0,
            createdAt = 0L,
            sizeBytes = 0L,
            tileCount = 0,
            tiles = emptyList(),
        )
        val far = near.copy(id = "lejos", name = "Lejos", centerLat = 41.0)

        val zones = OfflineOsmData.zonesForGeometry(
            zones = listOf(far, near),
            geometry = listOf(start, finish),
        )

        assertEquals(listOf("cerca"), zones.map { it.id })
    }

    @Test
    fun storedDataEnrichesRouteWithSpeedLimitsAndCameras() {
        val response = OsmRoadResponse(
            ways = listOf(
                OsmWay(
                    id = 1L,
                    tags = mapOf("highway" to "primary", "maxspeed" to "50"),
                    nodes = listOf(start, LatLng(40.00225, -3.7), mid),
                ),
                OsmWay(
                    id = 2L,
                    tags = mapOf(
                        "highway" to "primary",
                        "maxspeed" to "60",
                        "maxspeed:forward" to "80",
                    ),
                    nodes = listOf(mid, finish),
                ),
            ),
            cameras = listOf(SpeedCamera(99L, 40.00225, -3.7, "Radar", null)),
        )
        val stored = OfflineOsmData.fromOsmResponse(response)

        val result = OsmRoadData.apply(route(), stored.toOsmRoadResponse())

        assertEquals(50, result.steps[0].speedLimitKmh)
        assertEquals(80, result.steps[1].speedLimitKmh)
        assertEquals(1, result.speedCameras.size)
        assertEquals(50, result.speedCameras.single().speedLimitKmh)
    }

    @Test
    fun storedDataGivesSpeedLimitToImportedGpxNavigation() {
        val route = GpxCodec.toRoute(GpxTrack("Ruta GPX", listOf(start, mid, finish)))
        val response = OsmRoadResponse(
            ways = listOf(
                OsmWay(
                    id = 1L,
                    tags = mapOf("highway" to "primary", "maxspeed" to "50"),
                    nodes = listOf(start, mid, finish),
                ),
            ),
        )
        val stored = OfflineOsmData.fromOsmResponse(response)
        val enriched = OsmRoadData.apply(route, stored.toOsmRoadResponse())

        assertEquals(50, enriched.steps[0].speedLimitKmh)
        val update = NavigationSession(enriched).begin(start.latitude, start.longitude, 5f)
        assertEquals(50, update.guidance.speedLimitKmh)
    }

    @Test
    fun computesBoundsForCircularZone() {
        val bounds = OfflinePlanner.boundsFor(
            OfflineArea(
                kind = OfflineAreaKind.CIRCLE,
                centerLat = 40.0,
                centerLon = -3.7,
                radiusKm = 5.0,
            ),
        )

        assertNotNull(bounds)
        assertTrue(40.0 > bounds!!.south && 40.0 < bounds.north)
        assertTrue(-3.7 > bounds.west && -3.7 < bounds.east)
        assertEquals(0.0898, bounds.north - bounds.south, 0.002)
    }

    @Test
    fun backfillsLegacyZonesAndReportsUpdatedStatus() {
        val legacy = zone("legacy")
        val saved = mutableListOf<Pair<String, OfflineOsmData>>()
        val checked = mutableListOf<String>()
        val finished = mutableListOf<Pair<String, OfflineBackfillStatus>>()
        val osmData = OfflineOsmData(
            ways = listOf(OfflineSpeedWay(7L, listOf(start, mid), 50, 50)),
            cameras = listOf(SpeedCamera(99L, mid.latitude, mid.longitude, "Radar", 50)),
        )

        OfflineOsmBackfill.sync(
            zones = listOf(legacy),
            fetch = { zone ->
                assertEquals("legacy", zone.id)
                osmData
            },
            save = { zone, data -> saved.add(zone.id to data) },
            markEmpty = { zone -> checked.add(zone.id) },
            onZoneFinished = { zone, status -> finished.add(zone.id to status) },
        )

        assertEquals(listOf("legacy" to osmData), saved)
        assertTrue(checked.isEmpty())
        assertEquals(listOf("legacy" to OfflineBackfillStatus.UPDATED), finished)
    }

    @Test
    fun backfillMarksEmptyZonesAndReportsFailedOnesPending() {
        val empty = zone("empty")
        val failing = zone("failing")
        val saved = mutableListOf<String>()
        val checked = mutableListOf<String>()
        val finished = mutableListOf<Pair<String, OfflineBackfillStatus>>()

        OfflineOsmBackfill.sync(
            zones = listOf(empty, failing),
            fetch = { zone ->
                if (zone.id == "empty") OfflineOsmData() else null
            },
            save = { zone, _ -> saved.add(zone.id) },
            markEmpty = { zone -> checked.add(zone.id) },
            onZoneFinished = { zone, status -> finished.add(zone.id to status) },
        )

        assertEquals(listOf("empty"), checked)
        assertTrue(saved.isEmpty())
        assertEquals(
            listOf("empty" to OfflineBackfillStatus.UPDATED, "failing" to OfflineBackfillStatus.PENDING),
            finished,
        )
    }

    @Test
    fun backfillStatusesMarkZonesUpdatedUpdatingOrPending() {
        val legacy = zone("legacy")
        val current = zone("current")
        val pending = zone("pending")

        val statuses = buildBackfillStatuses(
            zones = listOf(legacy, current, pending),
            hasRecord = { it == "current" },
            updatingIds = setOf("legacy"),
        )

        assertEquals(OfflineBackfillStatus.UPDATING, statuses["legacy"])
        assertEquals(OfflineBackfillStatus.UPDATED, statuses["current"])
        assertEquals(OfflineBackfillStatus.PENDING, statuses["pending"])
    }

    @Test
    fun legacyZoneKeepsCircleOrPolygonForOsmQueries() {
        val legacyCircle = zone("circle")
        val circleArea = legacyCircle.toArea()

        assertEquals(OfflineAreaKind.CIRCLE, circleArea.kind)
        assertEquals(legacyCircle.centerLat, circleArea.centerLat, 0.0)
        assertEquals(legacyCircle.centerLon, circleArea.centerLon, 0.0)
        assertEquals(legacyCircle.radiusKm, circleArea.radiusKm, 0.0)
        assertTrue(circleArea.isValid)
        assertNotNull(OfflinePlanner.boundsFor(circleArea))

        val bounds = OfflineBounds(south = 39.9, west = -3.8, north = 40.1, east = -3.6)
        val rings = listOf(
            listOf(
                OfflineCoord(-3.8, 39.9),
                OfflineCoord(-3.6, 39.9),
                OfflineCoord(-3.6, 40.1),
                OfflineCoord(-3.8, 40.1),
            ),
        )
        val legacyRegion = legacyCircle.copy(
            id = "region",
            kind = OfflineAreaKind.REGION,
            radiusKm = 0.0,
            bounds = bounds,
            rings = rings,
        )
        val regionArea = legacyRegion.toArea()

        assertTrue(regionArea.hasPolygon)
        assertEquals(bounds, OfflinePlanner.boundsFor(regionArea))
        assertEquals(rings, regionArea.rings)
    }

    private fun zone(id: String): OfflineZone = OfflineZone(
        id = id,
        name = "Zona $id",
        centerLat = 40.0,
        centerLon = -3.7,
        radiusKm = 5.0,
        createdAt = 0L,
        sizeBytes = 0L,
        tileCount = 0,
        tiles = emptyList(),
    )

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
}
