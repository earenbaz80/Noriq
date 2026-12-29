package com.nvgps.app.navigation

import kotlin.math.max
import kotlin.math.roundToInt

/** Estadísticas de un trayecto: velocidad máxima y altitud máxima. */
data class TripStats(
    val maxSpeedMetersPerSecond: Float = 0f,
    val maxAltitudeMeters: Double? = null,
) {
    fun update(speedMetersPerSecond: Float, altitudeMeters: Double?): TripStats {
        val speed = if (speedMetersPerSecond.isFinite() && speedMetersPerSecond > 0f) {
            speedMetersPerSecond
        } else {
            0f
        }
        val altitude = altitudeMeters?.takeIf { it.isFinite() }
        val nextAltitude = when {
            altitude == null -> maxAltitudeMeters
            maxAltitudeMeters == null -> altitude
            else -> max(maxAltitudeMeters, altitude)
        }
        return TripStats(
            maxSpeedMetersPerSecond = max(maxSpeedMetersPerSecond, speed),
            maxAltitudeMeters = nextAltitude,
        )
    }

    fun maxSpeedKmh(): Int = (maxSpeedMetersPerSecond * 3.6f).roundToInt()

    fun maxSpeedMph(): Int = (maxSpeedMetersPerSecond * 2.236936f).roundToInt()

    fun speedFor(metric: Boolean): Int = if (metric) maxSpeedKmh() else maxSpeedMph()
}
