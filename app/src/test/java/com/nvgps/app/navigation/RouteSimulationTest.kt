package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RouteSimulationTest {
    private val start = LatLng(47.0, 15.0)
    private val north = LatLng(47.01, 15.0)
    private val east = LatLng(47.01, 15.02)

    @Test
    fun interpolatesMiddleOfSegment() {
        val geometry = listOf(start, north)
        val total = routeDistanceMeters(geometry)
        val middle = routePointAtDistance(geometry, total / 2.0)
        assertNotNull(middle)
        assertEquals(47.005, middle!!.latitude, 0.0005)
        assertEquals(15.0, middle.longitude, 0.00001)
        assertEquals(0f, middle.bearingDegrees, 0.5f)
    }

    @Test
    fun advancesToSecondSegmentAndBearing() {
        val geometry = listOf(start, north, east)
        val firstLeg = routeDistanceMeters(listOf(start, north))
        val point = routePointAtDistance(geometry, firstLeg + 10.0)
        assertNotNull(point)
        assertEquals(47.01, point!!.latitude, 0.0001)
        assertEquals(90f, point.bearingDegrees, 0.5f)
    }

    @Test
    fun clampsDistanceToRoute() {
        val geometry = listOf(start, north)
        val end = routePointAtDistance(geometry, 1_000_000.0)
        assertNotNull(end)
        assertEquals(north.latitude, end!!.latitude, 0.00001)
        val tooNegative = routePointAtDistance(geometry, -50.0)
        assertNotNull(tooNegative)
        assertEquals(start.latitude, tooNegative!!.latitude, 0.00001)
    }

    @Test
    fun returnsNullForInvalidGeometry() {
        assertNull(routePointAtDistance(emptyList(), 0.0))
        assertNull(routePointAtDistance(listOf(start), 0.0))
        assertNull(routePointAtDistance(listOf(start, start), 10.0))
    }
}
