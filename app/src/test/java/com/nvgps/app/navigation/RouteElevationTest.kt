package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteElevationTest {
    private fun geometry(count: Int): List<LatLng> {
        // Línea recta hacia el norte: cada paso mide ~111 m.
        return (0 until count).map { index -> LatLng(47.0 + index * 0.001, 15.0) }
    }

    @Test
    fun samplesIncludeStartAndEndAndRespectLimit() {
        val points = routeSamplePoints(geometry(41), maxPoints = 10)
        assertEquals(10, points.size)
        assertEquals(47.0, points.first().latitude, 1e-9)
        assertEquals(47.040, points.last().latitude, 1e-6)
        // Los puntos intermedios quedan repartidos de forma uniforme.
        assertEquals(47.0044, points[1].latitude, 3e-3)
        assertEquals(47.0222, points[5].latitude, 3e-3)
    }

    @Test
    fun samplingHandlesShortAndInvalidGeometry() {
        assertTrue(routeSamplePoints(emptyList()).isEmpty())
        assertEquals(1, routeSamplePoints(listOf(LatLng(47.0, 15.0))).size)
        val single = routeSamplePoints(listOf(LatLng(47.0, 15.0), LatLng(47.0, 15.0)), 20)
        assertEquals(listOf(LatLng(47.0, 15.0), LatLng(47.0, 15.0)), single)
        // No debe superar maxPoints aunque la petición sea mayor que la geometría.
        assertEquals(3, routeSamplePoints(geometry(5), maxPoints = 3).size)
    }

    @Test
    fun buildsProfileWithGainLossAndExtremes() {
        val samples = routeSamplePoints(geometry(5), maxPoints = 5)
        val elevations = listOf(100.0, 140.0, 120.0, 170.0, 150.0)
        val profile = buildElevationProfile(samples, elevations)
        assertNotNull(profile)
        profile!!
        assertEquals(5, profile.points.size)
        assertEquals(100.0, profile.minElevationMeters, 0.0)
        assertEquals(170.0, profile.maxElevationMeters, 0.0)
        assertEquals(90.0, profile.gainMeters, 0.0) // 40 + 50
        assertEquals(40.0, profile.lossMeters, 0.0) // 20 + 20
        assertTrue(profile.totalDistanceMeters > 400.0)
        assertEquals(0.0, profile.points.first().distanceMeters, 0.0)
        assertTrue(profile.points.last().distanceMeters > 400.0)
    }

    @Test
    fun ignoresNaNHeightsAndRejectsTooFewValidPoints() {
        val samples = routeSamplePoints(geometry(5), maxPoints = 5)
        val profile = buildElevationProfile(
            samples,
            listOf(100.0, Double.NaN, 130.0, Double.NaN, 110.0),
        )
        assertNotNull(profile)
        profile!!
        assertEquals(3, profile.points.size)
        assertEquals(100.0, profile.minElevationMeters, 0.0)
        assertEquals(130.0, profile.maxElevationMeters, 0.0)
        assertEquals(30.0, profile.gainMeters, 0.0)
        assertEquals(20.0, profile.lossMeters, 0.0)

        assertNull(buildElevationProfile(samples, listOf(100.0, Double.NaN, Double.NaN, Double.NaN, Double.NaN)))
        assertNull(buildElevationProfile(samples, emptyList()))
        assertNull(buildElevationProfile(emptyList(), listOf(1.0, 2.0)))
    }

    @Test
    fun parsesOpenMeteoElevationResponse() {
        val json = """{"latitude":[47.0,47.1],"longitude":[15.0,15.0],"elevation":[120.5,480.0]}"""
        val values = parseElevationResponse(json)
        assertEquals(listOf(120.5, 480.0), values)

        assertNull(parseElevationResponse("error"))
        assertNull(parseElevationResponse("{}"))
        assertNull(parseElevationResponse("""{"elevation":[]}"""))
    }
}
