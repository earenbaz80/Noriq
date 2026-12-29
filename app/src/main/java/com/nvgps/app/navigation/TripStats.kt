package com.nvgps.app.navigation

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Estadísticas de un trayecto: velocidad máxima, altitud máxima y pendiente
 * máxima cuesta arriba (en porcentaje, calculada entre dos posiciones).
 */
data class TripStats(
    val maxSpeedMetersPerSecond: Float = 0f,
    val maxAltitudeMeters: Double? = null,
    val maxSlopePercent: Double? = null,
    val lastAltitudeMeters: Double? = null,
) {
    /**
     * @param distanceMeters distancia horizontal recorrida desde la posición anterior,
     * si se conoce. Con ella y la altitud se calcula la pendiente del tramo.
     */
    fun update(
        speedMetersPerSecond: Float,
        altitudeMeters: Double?,
        distanceMeters: Double? = null,
    ): TripStats {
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
        val slope = if (
            altitude != null &&
            lastAltitudeMeters != null &&
            distanceMeters != null &&
            distanceMeters.isFinite() &&
            distanceMeters >= MIN_SLOPE_DISTANCE_METERS
        ) {
            ((altitude - lastAltitudeMeters) / distanceMeters * 100.0)
                .coerceIn(-MAX_SLOPE_PERCENT, MAX_SLOPE_PERCENT)
        } else {
            null
        }
        val nextSlope = when {
            slope == null -> maxSlopePercent
            maxSlopePercent == null -> slope
            else -> max(maxSlopePercent, slope)
        }
        return TripStats(
            maxSpeedMetersPerSecond = max(maxSpeedMetersPerSecond, speed),
            maxAltitudeMeters = nextAltitude,
            maxSlopePercent = nextSlope,
            lastAltitudeMeters = altitude ?: lastAltitudeMeters,
        )
    }

    fun maxSpeedKmh(): Int = (maxSpeedMetersPerSecond * 3.6f).roundToInt()

    fun maxSpeedMph(): Int = (maxSpeedMetersPerSecond * 2.236936f).roundToInt()

    fun speedFor(metric: Boolean): Int = if (metric) maxSpeedKmh() else maxSpeedMph()

    fun slopePercent(): Int? = maxSlopePercent?.roundToInt()

    companion object {
        private const val MIN_SLOPE_DISTANCE_METERS = 5.0
        private const val MAX_SLOPE_PERCENT = 30.0
    }
}
