package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteRequestBodyTest {
    @Test
    fun shortestRouteSendsShortestTrueAndFastestDoesNotSendIt() {
        val shortest = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(shortest = true),
        )
        assertTrue(shortest.contains("\"shortest\":true"))
        assertTrue(shortest.contains("\"costing_options\":{\"auto\":{\"shortest\":true}}"))

        val fastest = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(shortest = false),
        )
        assertFalse(fastest.contains("shortest"))
        assertTrue(fastest.contains("\"costing\":\"auto\""))
    }

    @Test
    fun hikingSendsMountainTrailOptions() {
        val body = buildRouteRequestBody(
            47.0, 15.4, 47.05, 15.45,
            RouteOptions(profile = VehicleProfile.HIKING),
        )
        assertTrue(body.contains("\"costing\":\"pedestrian\""))
        assertTrue(body.contains("\"max_hiking_difficulty\":6"))
        assertTrue(body.contains("\"use_hills\":1.0"))
        assertTrue(body.contains("\"use_tracks\":1.0"))
        assertFalse(body.contains("\"use_tolls\""))
    }

    @Test
    fun transitUsesMultimodalCostingWithoutAvoidOptions() {
        val body = buildRouteRequestBody(
            47.0, 15.4, 47.05, 15.45,
            RouteOptions(
                avoidTolls = true,
                avoidHighways = true,
                avoidFerries = true,
                avoidUnpaved = true,
                avoidTunnels = true,
                profile = VehicleProfile.TRANSIT,
            ),
        )
        assertTrue(body.contains("\"costing\":\"multimodal\""))
        assertFalse(body.contains("\"use_tolls\""))
        assertFalse(body.contains("\"use_highways\""))
        assertFalse(body.contains("\"use_ferry\""))
        assertFalse(body.contains("\"use_tracks\""))
        assertFalse(body.contains("\"tunnel_penalty\""))
        assertFalse(body.contains("\"max_hiking_difficulty\""))
    }

    @Test
    fun alternatesAreRequestedOnlyWhenEnabled() {
        val withAlternates = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(alternates = 3),
        )
        assertTrue(withAlternates.contains("\"alternates\":3"))

        val capped = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(alternates = 9),
        )
        assertTrue(capped.contains("\"alternates\":3"))

        val without = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(),
        )
        assertFalse(without.contains("alternates"))
    }

    @Test
    fun variantsPickFastestShortestAndCheapestRoutes() {
        val fastest = route(distanceKm = 30.0, minutes = 25.0, hasToll = true)
        val shortest = route(distanceKm = 24.0, minutes = 32.0, hasToll = true)
        val cheapest = route(distanceKm = 28.0, minutes = 34.0, hasToll = false)
        val variants = buildRouteVariants(fastest, listOf(shortest, cheapest))

        assertEquals(
            listOf(
                RouteVariantKind.FASTEST,
                RouteVariantKind.SHORTEST,
                RouteVariantKind.ECONOMICAL,
            ),
            variants.map { it.kind },
        )
        assertTrue(variants[0].route === fastest)
        assertTrue(variants[1].route === shortest)
        assertTrue(variants[2].route === cheapest)
    }

    @Test
    fun tollFreeFastestIsNotDuplicatedAsCheapest() {
        val fastest = route(distanceKm = 20.0, minutes = 18.0, hasToll = false)
        val alternative = route(distanceKm = 22.0, minutes = 24.0, hasToll = false)
        val variants = buildRouteVariants(fastest, listOf(alternative))

        assertEquals(
            listOf(RouteVariantKind.FASTEST, RouteVariantKind.ALTERNATIVE),
            variants.map { it.kind },
        )
    }

    private fun route(distanceKm: Double, minutes: Double, hasToll: Boolean): RouteResult =
        RouteResult(
            geometry = listOf(LatLng(19.0, -99.0), LatLng(19.1, -99.1)),
            steps = emptyList(),
            distanceMeters = distanceKm * 1000.0,
            durationSeconds = minutes * 60.0,
            hasToll = hasToll,
        )
}
