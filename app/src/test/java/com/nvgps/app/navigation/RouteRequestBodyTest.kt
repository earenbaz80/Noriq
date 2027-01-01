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
    fun economicalRouteAvoidsTollsAndSoftensHighways() {
        val body = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(economical = true),
        )
        assertTrue(body.contains("\"use_tolls\":0.0"))
        assertTrue(body.contains("\"use_highways\":0.4"))
        assertTrue(body.contains("\"top_speed\":100"))
        assertFalse(body.contains("\"shortest\""))

        val withAvoidHighways = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(economical = true, avoidHighways = true),
        )
        assertTrue(withAvoidHighways.contains("\"use_highways\":0.0"))
        assertTrue(withAvoidHighways.contains("\"use_tolls\":0.0"))
        assertTrue(withAvoidHighways.contains("\"top_speed\":100"))
    }

    @Test
    fun scenicRouteAvoidsHighwaysAndPenalizesTolls() {
        val body = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(scenic = true),
        )
        assertTrue(body.contains("\"use_highways\":0.0"))
        assertTrue(body.contains("\"use_tolls\":0.2"))
        assertFalse(body.contains("\"top_speed\""))

        val withAvoidTolls = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(scenic = true, avoidTolls = true),
        )
        assertTrue(withAvoidTolls.contains("\"use_tolls\":0.0"))
        assertFalse(withAvoidTolls.contains("\"use_tolls\":0.2"))
        assertTrue(withAvoidTolls.contains("\"use_highways\":0.0"))
    }

    @Test
    fun economicalAndScenicOptionsOnlyApplyToMotorizedProfiles() {
        val body = buildRouteRequestBody(
            19.4326, -99.1332, 19.0414, -98.2063,
            RouteOptions(economical = true, scenic = true, profile = VehicleProfile.BICYCLE),
        )
        assertFalse(body.contains("use_tolls"))
        assertFalse(body.contains("use_highways"))
        assertFalse(body.contains("top_speed"))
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

    @Test
    fun routeModeLabelsPrimaryVariantWithoutDuplicates() {
        val primary = route(distanceKm = 20.0, minutes = 18.0, hasToll = false)
        val alt = route(distanceKm = 22.0, minutes = 24.0, hasToll = false)
        val variants = listOf(
            RouteVariant(RouteVariantKind.FASTEST, primary),
            RouteVariant(RouteVariantKind.ECONOMICAL, alt),
        )

        val scenic = labelPrimaryVariant(variants, primary, RouteVariantKind.SCENIC)
        assertEquals(
            listOf(RouteVariantKind.SCENIC, RouteVariantKind.ECONOMICAL),
            scenic.map { it.kind },
        )

        val economical = labelPrimaryVariant(variants, primary, RouteVariantKind.ECONOMICAL)
        assertEquals(
            listOf(RouteVariantKind.ECONOMICAL, RouteVariantKind.ALTERNATIVE),
            economical.map { it.kind },
        )
        assertTrue(economical[0].route === primary)
        assertTrue(economical[1].route === alt)

        assertEquals(variants, labelPrimaryVariant(variants, primary, null))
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
