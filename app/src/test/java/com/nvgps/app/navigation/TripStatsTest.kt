package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripStatsTest {
    @Test
    fun emptyStatsStartAtZero() {
        val stats = TripStats()
        assertEquals(0, stats.maxSpeedKmh())
        assertEquals(0, stats.maxSpeedMph())
        assertEquals(0, stats.speedFor(true))
        assertEquals(0, stats.speedFor(false))
        assertNull(stats.maxAltitudeMeters)
    }

    @Test
    fun updateKeepsMaximumSpeedAndAltitude() {
        var stats = TripStats()
        stats = stats.update(10f, 650.0)
        assertEquals(36, stats.maxSpeedKmh())
        assertEquals(22, stats.maxSpeedMph())
        assertEquals(36, stats.speedFor(true))
        assertEquals(22, stats.speedFor(false))
        assertEquals(650.0, stats.maxAltitudeMeters!!, 0.001)

        stats = stats.update(5f, 700.0)
        assertEquals(36, stats.maxSpeedKmh())
        assertEquals(700.0, stats.maxAltitudeMeters!!, 0.001)

        stats = stats.update(20f, 600.0)
        assertEquals(72, stats.maxSpeedKmh())
        assertEquals(700.0, stats.maxAltitudeMeters!!, 0.001)
    }

    @Test
    fun updateTracksMaximumUphillSlope() {
        var stats = TripStats()
        assertNull(stats.maxSlopePercent)
        assertNull(stats.slopePercent())
        stats = stats.update(10f, 100.0, 100.0)
        assertNull(stats.maxSlopePercent)

        stats = stats.update(10f, 110.0, 100.0)
        assertEquals(10, stats.slopePercent())

        stats = stats.update(10f, 105.0, 100.0)
        assertEquals(10, stats.slopePercent())

        stats = stats.update(10f, 140.0, 100.0)
        assertEquals(30, stats.slopePercent())

        val shortHop = stats.update(10f, 145.0, 1.0)
        assertEquals(30, shortHop.slopePercent())
        assertEquals(145.0, shortHop.lastAltitudeMeters!!, 0.001)
    }

    @Test
    fun invalidValuesAreIgnored() {
        val stats = TripStats().update(10f, 500.0)
        val afterNegative = stats.update(-3f, null)
        assertEquals(36, afterNegative.maxSpeedKmh())
        assertEquals(500.0, afterNegative.maxAltitudeMeters!!, 0.001)

        val afterNan = stats.update(Float.NaN, Double.NaN)
        assertEquals(36, afterNan.maxSpeedKmh())
        assertEquals(500.0, afterNan.maxAltitudeMeters!!, 0.001)

        val afterInfinite = stats.update(Float.POSITIVE_INFINITY, null)
        assertEquals(36, afterInfinite.maxSpeedKmh())

        val noAltitude = TripStats().update(10f, null)
        assertNull(noAltitude.maxAltitudeMeters)
        assertEquals(36, noAltitude.maxSpeedKmh())
    }
}
