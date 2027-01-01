package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitModelsTest {
    private fun stop(name: String) = TransitStopRef(
        name = name,
        stopId = "stop-$name",
        latitude = 47.07,
        longitude = 15.44,
    )

    private fun leg(
        mode: String,
        seconds: Int,
        start: Long,
        distance: Double,
        line: String? = null,
    ) = TransitLeg(
        mode = mode,
        from = stop("$mode-from"),
        to = stop("$mode-to"),
        startEpochMillis = start,
        endEpochMillis = start + seconds * 1000L,
        scheduledStartEpochMillis = start,
        scheduledEndEpochMillis = start + seconds * 1000L,
        durationSeconds = seconds,
        distanceMeters = distance,
        line = line,
        headsign = "Centro",
        agency = "Empresa",
        routeColor = "008232",
        realTime = true,
        cancelled = false,
        geometry = listOf(
            LatLng(47.07, 15.44),
            LatLng(47.071, 15.441),
        ),
    )

    @Test
    fun decodesMotisPolylineWithSevenDecimals() {
        val points = decodeTransitPolyline("_dux`[y}nneHbu@rqA??")
        assertTrue(points.size >= 2)
        assertEquals(47.070728, points[0].latitude, 1e-6)
        assertEquals(15.4394605, points[0].longitude, 1e-6)
        assertEquals(47.0706414, points[1].latitude, 1e-6)
    }

    @Test
    fun convertsItineraryIntoNavigableRoute() {
        val itinerary = TransitItinerary(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 1_540_000L,
            durationSeconds = 540,
            transfers = 0,
            legs = listOf(
                leg("WALK", 120, 1_000_000L, 200.0),
                leg("TRAM", 300, 1_200_000L, 1500.0, line = "16"),
                leg("WALK", 120, 1_500_000L, 100.0),
            ),
        )
        val route = itinerary.toRouteResult(
            walkTemplate = "Camina hasta %1\$s",
            transitTemplate = "Toma %1\$s hacia %2\$s y baja en %3\$s",
            arrivalText = "Llegada",
        )
        assertEquals(540.0, route.durationSeconds, 0.01)
        assertEquals(1800.0, route.distanceMeters, 0.01)
        assertEquals(4, route.steps.size)
        assertEquals("Camina hasta WALK-to", route.steps[0].instruction)
        assertEquals("Toma 16 hacia Centro y baja en TRAM-to", route.steps[1].instruction)
        assertEquals("Camina hasta WALK-to", route.steps[2].instruction)
        assertEquals("Llegada", route.steps[3].instruction)
        assertEquals(0, itinerary.connections)
        assertNotNull(route.geometry)
        assertTrue(route.geometry.size >= 2)
    }

    @Test
    fun countsConnectionsBetweenTransitLegs() {
        val itinerary = TransitItinerary(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 2_000_000L,
            durationSeconds = 1000,
            transfers = 1,
            legs = listOf(
                leg("WALK", 60, 1_000_000L, 80.0),
                leg("BUS", 300, 1_100_000L, 2000.0, line = "40"),
                leg("WALK", 120, 1_400_000L, 150.0),
                leg("TRAM", 300, 1_600_000L, 1800.0, line = "6"),
                leg("WALK", 60, 1_900_000L, 90.0),
            ),
        )
        assertEquals(1, itinerary.connections)
        assertTrue(itinerary.hasTransit)
    }

    @Test
    fun selectsOnlyItinerariesWithTransitWhenAvailable() {
        val walking = TransitItinerary(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 1_600_000L,
            durationSeconds = 600,
            transfers = 0,
            legs = listOf(leg("WALK", 600, 1_000_000L, 800.0)),
        )
        val first = TransitItinerary(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 1_500_000L,
            durationSeconds = 500,
            transfers = 0,
            legs = listOf(leg("BUS", 500, 1_000_000L, 3000.0, line = "1")),
        )
        val second = first.copy(startEpochMillis = 1_100_000L, durationSeconds = 400)
        val selected = selectTransitItineraries(listOf(walking, first, second))
        assertEquals(2, selected.size)
        assertTrue(selected.none { it === walking })
        val fallback = selectTransitItineraries(listOf(walking))
        assertEquals(1, fallback.size)
        assertTrue(fallback.first() === walking)
    }
}
