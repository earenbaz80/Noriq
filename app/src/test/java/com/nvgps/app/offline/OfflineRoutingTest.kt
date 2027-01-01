package com.nvgps.app.offline

import com.nvgps.app.navigation.LatLng
import com.nvgps.app.navigation.RouteResponse
import com.nvgps.app.navigation.RouteResult
import com.nvgps.app.navigation.RouteVariant
import com.nvgps.app.navigation.RouteVariantKind
import com.nvgps.app.navigation.VehicleProfile
import com.nvgps.app.navigation.routeVariantsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineRoutingTest {
    @Test
    fun selectsFiveDegreeSegmentForGraz() {
        val area = OfflineArea(
            name = "Graz",
            centerLat = 47.0614,
            centerLon = 15.4095,
            radiusKm = 5.0,
        )

        assertEquals(listOf("E15_N45.rd5"), OfflineRouting.segmentNames(area))
    }

    @Test
    fun selectsSeveralSegmentsForCountryBounds() {
        val area = OfflineArea(
            kind = OfflineAreaKind.COUNTRY,
            name = "Austria",
            centerLat = 47.6,
            centerLon = 14.1,
            radiusKm = 0.0,
            bounds = OfflineBounds(south = 46.3, west = 9.5, north = 49.1, east = 17.2),
            rings = listOf(
                listOf(
                    OfflineCoord(9.5, 46.3),
                    OfflineCoord(17.2, 46.3),
                    OfflineCoord(17.2, 49.1),
                    OfflineCoord(9.5, 49.1),
                ),
            ),
        )
        val names = OfflineRouting.segmentNames(area)

        assertEquals(
            listOf("E5_N45.rd5", "E10_N45.rd5", "E15_N45.rd5"),
            names,
        )
    }

    @Test
    fun namesSegmentsWithWestAndSouthCoordinates() {
        val area = OfflineArea(
            centerLat = -34.6,
            centerLon = -58.4,
            radiusKm = 3.0,
        )

        assertEquals(listOf("W60_S35.rd5"), OfflineRouting.segmentNames(area))
        assertEquals(
            "https://brouter.de/brouter/segments4/W60_S35.rd5",
            OfflineRouting.segmentUrl("W60_S35.rd5"),
        )
    }

    @Test
    fun mapsBrouterCommandsToManeuverTypesAndSpanishText() {
        assertEquals(15, OfflineRouting.maneuverTypeFor(2))
        assertEquals(10, OfflineRouting.maneuverTypeFor(5))
        assertEquals(26, OfflineRouting.maneuverTypeFor(13))
        assertEquals(8, OfflineRouting.maneuverTypeFor(1))
        assertEquals("Gira a la izquierda", OfflineRouting.instructionFor(2, 0))
        assertEquals("Gira a la derecha", OfflineRouting.instructionFor(5, 0))
        assertTrue(OfflineRouting.instructionFor(13, 3).contains("salida 3"))
    }

    @Test
    fun offlinePreferredVariantFollowsRouteMode() {
        val car = OfflineRouting.preferredVariantFor(
            com.nvgps.app.navigation.RouteOptions(economical = true),
            null,
        )
        assertEquals(RouteVariantKind.ECONOMICAL, car)

        val explicit = OfflineRouting.preferredVariantFor(
            com.nvgps.app.navigation.RouteOptions(economical = true),
            RouteVariantKind.ALTERNATIVE,
        )
        assertEquals(RouteVariantKind.ALTERNATIVE, explicit)

        val scenic = OfflineRouting.preferredVariantFor(
            com.nvgps.app.navigation.RouteOptions(scenic = true),
            null,
        )
        assertNull(scenic)

        val bicycle = OfflineRouting.preferredVariantFor(
            com.nvgps.app.navigation.RouteOptions(
                economical = true,
                profile = VehicleProfile.BICYCLE,
            ),
            null,
        )
        assertNull(bicycle)
    }

    @Test
    fun picksProfileForEachVehicle() {
        assertEquals("car-fast.brf", OfflineRouting.profileFor(VehicleProfile.CAR))
        assertEquals(
            "car-eco.brf",
            OfflineRouting.profileFor(VehicleProfile.CAR, RouteVariantKind.ECONOMICAL),
        )
        assertEquals("trekking.brf", OfflineRouting.profileFor(VehicleProfile.BICYCLE))
        assertEquals("hiking-mountain.brf", OfflineRouting.profileFor(VehicleProfile.HIKING))
        assertNull(OfflineRouting.profileFor(VehicleProfile.TRANSIT))
    }

    @Test
    fun convertsBrouterJsonToRouteResultAndStepSequence() {
        val json = brouterJson(
            coordinates = """[[15.4000, 47.0600, 0], [15.4010, 47.0600, 0], [15.4020, 47.0600, 0], [15.4030, 47.0600, 0]]""",
            totalTime = "60",
            times = "[0, 20, 40, 60]",
            voicehints = "[[1, 2, 0, 100, 0], [2, 5, 0, 120, 0]]",
        )

        val route = OfflineRouting.parseTrackJson(json)

        assertNotNull(route)
        route!!
        assertEquals(4, route.geometry.size)
        assertEquals(LatLng(47.0600, 15.4000), route.geometry.first())
        assertEquals(LatLng(47.0600, 15.4030), route.geometry.last())
        assertTrue(route.distanceMeters in 200.0..260.0)
        assertEquals(60.0, route.durationSeconds, 0.001)

        assertEquals(listOf(1, 15, 10, 4), route.steps.map { it.type })
        assertEquals(
            listOf(
                "Sigue la ruta.",
                "Gira a la izquierda",
                "Gira a la derecha",
                "Llegada a tu destino.",
            ),
            route.steps.map { it.instruction },
        )
        assertEquals(0.0, route.steps.first().startDistanceMeters, 0.001)
        assertEquals(route.steps[1].startDistanceMeters, route.steps[0].endDistanceMeters, 0.001)
        assertEquals(route.steps[2].startDistanceMeters, route.steps[1].endDistanceMeters, 0.001)
        assertEquals(route.distanceMeters, route.steps[2].endDistanceMeters, 0.001)
        assertEquals(route.distanceMeters, route.steps.last().startDistanceMeters, 0.001)
        assertEquals(route.distanceMeters, route.steps.last().endDistanceMeters, 0.001)
        assertEquals(0.0, route.steps.last().lengthMeters, 0.001)
        assertEquals(listOf(20.0, 20.0, 20.0, 0.0), route.steps.map { it.timeSeconds })
        assertEquals(route.steps.sumOf { it.lengthMeters }, route.distanceMeters, 0.001)
    }

    @Test
    fun convertsRoundaboutExitAndKeepsArrivalStep() {
        val json = brouterJson(
            coordinates = """[[15.4000, 47.0600, 0], [15.4010, 47.0600, 0], [15.4020, 47.0600, 0]]""",
            totalTime = "30",
            times = "[0, 10, 30]",
            voicehints = "[[-1, 17, 0, 0, 0], [1, 13, 3, 0, 0]]",
        )

        val route = OfflineRouting.parseTrackJson(json)

        assertNotNull(route)
        route!!
        assertEquals(3, route.steps.size)
        assertEquals(26, route.steps[1].type)
        assertEquals("Entra en la rotonda y toma la salida 3", route.steps[1].instruction)
        assertEquals(10.0, route.steps[0].timeSeconds, 0.001)
        assertEquals(20.0, route.steps[1].timeSeconds, 0.001)
        assertEquals(4, route.steps.last().type)
        assertEquals("Llegada a tu destino.", route.steps.last().instruction)
        assertEquals(route.distanceMeters, route.steps.last().startDistanceMeters, 0.001)
    }

    @Test
    fun addsDepartureAndArrivalWhenBrouterHasNoVoiceHints() {
        val json = brouterJson(
            coordinates = """[[15.4000, 47.0600, 0], [15.4020, 47.0600, 0]]""",
            totalTime = "10",
            times = "[0, 10]",
            voicehints = null,
        )

        val route = OfflineRouting.parseTrackJson(json)

        assertNotNull(route)
        route!!
        assertEquals(2, route.steps.size)
        assertEquals(1, route.steps[0].type)
        assertEquals("Sigue la ruta.", route.steps[0].instruction)
        assertEquals(0.0, route.steps[0].startDistanceMeters, 0.001)
        assertEquals(route.distanceMeters, route.steps[0].endDistanceMeters, 0.001)
        assertEquals(10.0, route.steps[0].timeSeconds, 0.001)
        assertEquals(4, route.steps[1].type)
        assertEquals(route.distanceMeters, route.steps[1].startDistanceMeters, 0.001)
    }

    @Test
    fun estimatesStepTimesWhenTimesArrayIsMissing() {
        val json = brouterJson(
            coordinates = """[[15.4000, 47.0600, 0], [15.4010, 47.0600, 0], [15.4020, 47.0600, 0]]""",
            totalTime = "100",
            times = null,
            voicehints = "[[1, 5, 0, 0, 0]]",
        )

        val route = OfflineRouting.parseTrackJson(json)

        assertNotNull(route)
        route!!
        assertEquals(3, route.steps.size)
        assertTrue(route.steps[0].timeSeconds in 40.0..60.0)
        assertTrue(route.steps[1].timeSeconds in 40.0..60.0)
        assertEquals(100.0, route.steps[0].timeSeconds + route.steps[1].timeSeconds, 0.5)
    }

    @Test
    fun rejectsInvalidBrouterJson() {
        assertNull(OfflineRouting.parseTrackJson("no es json"))
        assertNull(OfflineRouting.parseTrackJson("{}"))
        assertNull(
            OfflineRouting.parseTrackJson(
                brouterJson(
                    coordinates = """[[15.4000, 47.0600, 0]]""",
                    totalTime = "0",
                    times = null,
                    voicehints = null,
                ),
            ),
        )
    }

    @Test
    fun usesOfflineRoutingOnlyWhenZoneWithDataCoversStartAndDestination() {
        val start = 47.0614 to 15.4095
        val finish = 47.0900 to 15.4300
        val bothZone = zone("ambas", 47.075, 15.420, hasData = true, radiusKm = 10.0)
        val startZone = zone("inicio", start.first, start.second, hasData = true, radiusKm = 2.0)
        val endZone = zone("destino", finish.first, finish.second, hasData = true, radiusKm = 2.0)
        val noDataZone = zone("ambas-sin-datos", 47.075, 15.420, hasData = false, radiusKm = 10.0)
        val hasData: (OfflineZone) -> Boolean = { it.routingSegments.isNotEmpty() }
        fun available(zones: List<OfflineZone>) = OfflineRouting.routingAvailableFor(
            zones, hasData, start.first, start.second, finish.first, finish.second,
        )

        assertTrue(available(listOf(bothZone)))
        assertFalse(available(listOf(startZone)))
        assertFalse(available(listOf(endZone)))
        assertFalse(available(listOf(noDataZone)))
        assertTrue(available(listOf(startZone, endZone, bothZone)))
    }

    @Test
    fun selectsFastestEconomicalAndAlternativeOfflineVariants() {
        val base = route(1000.0, 100.0, 47.00)
        val shorter = route(900.0, 120.0, 47.01)
        val alternative = route(1100.0, 110.0, 47.02)
        val economical = route(950.0, 125.0, 47.03)

        val variants = OfflineRouting.selectOfflineVariants(
            listOf(base, shorter, alternative),
            economical,
        )

        assertEquals(
            listOf(
                RouteVariantKind.FASTEST,
                RouteVariantKind.ECONOMICAL,
                RouteVariantKind.ALTERNATIVE,
                RouteVariantKind.ALTERNATIVE,
            ),
            variants.map { it.kind },
        )
        assertEquals(
            listOf(base, economical, shorter, alternative),
            variants.map { it.route },
        )

        val withoutDuplicates = OfflineRouting.selectOfflineVariants(listOf(base, shorter), base)
        assertEquals(
            listOf(RouteVariantKind.FASTEST, RouteVariantKind.ALTERNATIVE),
            withoutDuplicates.map { it.kind },
        )
    }

    @Test
    fun skipsExtraVariantsForLongRoutes() {
        assertTrue(OfflineRouting.allowsOfflineVariants(10_000.0))
        assertFalse(OfflineRouting.allowsOfflineVariants(100_000.0))
    }

    @Test
    fun keepsExplicitOfflineVariantKinds() {
        val fastest = route(1000.0, 100.0, 47.00)
        val economical = route(950.0, 120.0, 47.01)
        val response = RouteResponse(
            route = fastest,
            variants = listOf(
                RouteVariant(RouteVariantKind.FASTEST, fastest),
                RouteVariant(RouteVariantKind.ECONOMICAL, economical),
            ),
        )

        val variants = routeVariantsFor(response, fastest, VehicleProfile.CAR)

        assertEquals(
            listOf(RouteVariantKind.FASTEST, RouteVariantKind.ECONOMICAL),
            variants.map { it.kind },
        )
        assertTrue(variants[0].route === fastest)
        assertTrue(variants[1].route === economical)
    }

    private fun route(
        distanceMeters: Double,
        durationSeconds: Double,
        latitude: Double,
    ): RouteResult = RouteResult(
        geometry = listOf(LatLng(latitude, 15.0), LatLng(latitude + 0.001, 15.0)),
        steps = emptyList(),
        distanceMeters = distanceMeters,
        durationSeconds = durationSeconds,
    )

    private fun zone(
        id: String,
        latitude: Double,
        longitude: Double,
        hasData: Boolean,
        radiusKm: Double = 5.0,
    ): OfflineZone = OfflineZone(
        id = id,
        name = id,
        centerLat = latitude,
        centerLon = longitude,
        radiusKm = radiusKm,
        createdAt = 0L,
        sizeBytes = 0L,
        tileCount = 0,
        tiles = emptyList(),
        routingSegments = if (hasData) listOf("E15_N45.rd5") else emptyList(),
    )

    private fun brouterJson(
        coordinates: String,
        totalTime: String,
        times: String?,
        voicehints: String?,
    ): String {
        val extra = buildList {
            if (times != null) add("\"times\": $times")
            if (voicehints != null) add("\"voicehints\": $voicehints")
            add("\"messages\": []")
        }.joinToString(",\n        ")
        return """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "properties": {
                "creator": "BRouter-1.7.11",
                "track-length": "227",
                "total-time": "$totalTime",
                $extra
              },
              "geometry": {
                "type": "LineString",
                "coordinates": $coordinates
              }
            }
          ]
        }
        """.trimIndent()
    }
}
