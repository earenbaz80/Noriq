package com.nvgps.app.navigation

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
}
