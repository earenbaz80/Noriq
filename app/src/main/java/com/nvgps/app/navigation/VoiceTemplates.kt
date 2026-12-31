package com.nvgps.app.navigation

import java.util.Locale
import kotlin.math.roundToInt

/** Fases del aviso hablado, como en una guía de navegación por voz. */
enum class VoicePhase {
    START,
    EARLY,
    PREPARE,
    APPROACH,
    IMMEDIATE,
    LANE,
    RADAR,
    DANGER_ZONE,
    AVERAGE_SPEED_ZONE,
    SPEED_LIMIT,
    ARRIVED,
    REROUTE,
}

/** Variantes de español para la voz y las distancias habladas. */
enum class SpanishVariant(val tag: String) {
    SPAIN("es-ES"),
    UNITED_STATES("es-US"),
}

/**
 * Plantillas de los avisos de voz en español. España usa metros y kilómetros;
 * Estados Unidos usa pies y millas. Las frases usan las indicaciones verbales
 * de Valhalla cuando existen y, si no, la instrucción normal de la maniobra.
 */
data class VoiceTemplates(
    val variant: SpanishVariant = SpanishVariant.SPAIN,
) {
    private val metric: Boolean get() = variant == SpanishVariant.SPAIN

    fun start(instruction: String, prefix: String = "Navegación iniciada."): String {
        val clean = instruction.trim()
        return if (clean.isEmpty()) prefix else "$prefix $clean"
    }

    fun early(distanceMeters: Double, step: RouteStep): String {
        val text = step.verbalAlert?.trim().takeUnless { it.isNullOrEmpty() } ?: step.instruction
        return withDistance(distanceMeters, text)
    }

    fun prepare(distanceMeters: Double, step: RouteStep): String {
        val text = step.verbalPre?.trim().takeUnless { it.isNullOrEmpty() } ?: step.instruction
        return withDistance(distanceMeters, text)
    }

    fun approach(distanceMeters: Double, step: RouteStep): String {
        val text = step.verbalPre?.trim().takeUnless { it.isNullOrEmpty() } ?: step.instruction
        return withDistance(distanceMeters, text)
    }

    fun immediate(step: RouteStep): String {
        val text = step.verbalSuccinct?.trim().takeUnless { it.isNullOrEmpty() } ?: step.instruction
        return cleanInstruction(text)
    }

    fun lane(hint: String): String {
        val clean = hint.trim()
        return if (clean.isEmpty()) "Mantente en el carril indicado." else "Carril: $clean"
    }

    fun radar(
        distanceMeters: Double,
        speedLimitKmh: Int?,
        type: SpeedCameraType? = null,
    ): String {
        val label = when (type) {
            SpeedCameraType.FIXED -> "Radar fijo"
            SpeedCameraType.MOBILE -> "Radar móvil"
            SpeedCameraType.RED_LIGHT -> "Cámara de semáforo"
            SpeedCameraType.AVERAGE_SPEED -> "Radar de velocidad media"
            SpeedCameraType.FIXED_RED_LIGHT -> "Cámara fija y semáforo"
            SpeedCameraType.RESTRICTED -> "Cámara de restricción"
            null -> "Radar"
        }
        val base = "$label a ${distancePhrase(distanceMeters)}."
        if (speedLimitKmh == null || speedLimitKmh <= 0) return base
        val limit = if (metric) {
            "$speedLimitKmh km/h"
        } else {
            "${(speedLimitKmh / 1.609344).roundToInt()} mph"
        }
        return "$base Límite $limit."
    }

    fun dangerZone(distanceMeters: Double): String =
        "Zona de peligro a ${distancePhrase(distanceMeters)}."

    fun dangerZoneEntry(): String = "Entras en una zona de peligro."

    fun dangerZoneExit(): String = "Sales de la zona de peligro."

    fun averageSpeedZoneEntry(speedLimitKmh: Int?): String {
        val base = "Entras en un tramo de velocidad media."
        if (speedLimitKmh == null || speedLimitKmh <= 0) return base
        val limit = if (metric) {
            "$speedLimitKmh km/h"
        } else {
            "${(speedLimitKmh / 1.609344).roundToInt()} mph"
        }
        return "$base Límite $limit."
    }

    fun averageSpeedZoneExit(): String = "Sales del tramo de velocidad media."

    fun speedLimit(speedLimitKmh: Int): String {
        val limit = if (metric) {
            "$speedLimitKmh km/h"
        } else {
            "${(speedLimitKmh / 1.609344).roundToInt()} mph"
        }
        return "Límite $limit."
    }

    fun overspeed(speedLimitKmh: Int?): String {
        if (speedLimitKmh == null || speedLimitKmh <= 0) return "Exceso de velocidad."
        val limit = if (metric) {
            "$speedLimitKmh km/h"
        } else {
            "${(speedLimitKmh / 1.609344).roundToInt()} mph"
        }
        return "Exceso de velocidad. Límite $limit."
    }

    fun arrived(): String = "Has llegado a tu destino."

    fun rerouting(): String = "Recalculando ruta."

    fun distancePhrase(distanceMeters: Double): String {
        val meters = distanceMeters.coerceAtLeast(0.0)
        return if (metric) metricDistance(meters) else imperialDistance(meters)
    }

    private fun withDistance(distanceMeters: Double, instruction: String): String {
        val clean = cleanInstruction(instruction)
        val lowerFirst = clean.replaceFirstChar { ch ->
            if (ch.isUpperCase()) ch.lowercase() else ch.toString()
        }
        return "En ${distancePhrase(distanceMeters)}, $lowerFirst"
    }

    private fun cleanInstruction(text: String): String =
        text.trim().ifEmpty { "Sigue la ruta." }

    private fun metricDistance(meters: Double): String {
        if (meters < 1000.0) {
            val rounded = if (meters >= 100.0) {
                ((meters / 50.0).roundToInt() * 50).coerceAtLeast(50)
            } else {
                ((meters / 10.0).roundToInt() * 10).coerceAtLeast(10)
            }
            return if (rounded >= 1000) "1 kilómetro" else "$rounded metros"
        }
        val km = meters / 1000.0
        if (km < 10.0) {
            val rounded = (km * 2.0).roundToInt() / 2.0
            if (rounded <= 1.0) return "1 kilómetro"
            val text = if (rounded % 1.0 == 0.0) rounded.toInt().toString()
            else rounded.toString().replace('.', ',')
            return "$text kilómetros"
        }
        return "${km.roundToInt()} kilómetros"
    }

    private fun imperialDistance(meters: Double): String {
        val feet = meters * 3.28084
        if (feet < 800.0) {
            val rounded = ((feet / 50.0).roundToInt() * 50).coerceAtLeast(50)
            return "$rounded pies"
        }
        val miles = meters / 1609.344
        if (miles < 10.0) {
            val rounded = (miles * 10.0).roundToInt() / 10.0
            if (rounded == 1.0) return "1 milla"
            return "${rounded.toString().replace('.', ',')} millas"
        }
        return "${miles.roundToInt()} millas"
    }

    companion object {
        fun forLocale(locale: Locale = Locale.getDefault()): VoiceTemplates {
            val unitedStates = locale.language.equals("es", ignoreCase = true) &&
                locale.country.equals("US", ignoreCase = true)
            return VoiceTemplates(
                variant = if (unitedStates) SpanishVariant.UNITED_STATES else SpanishVariant.SPAIN,
            )
        }

        fun ttsLocale(variant: SpanishVariant): Locale =
            Locale.forLanguageTag(variant.tag)
    }
}
