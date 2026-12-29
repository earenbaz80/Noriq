package com.nvgps.app.navigation

import kotlin.math.roundToInt

/**
 * Datos básicos de conducción por país: unidades, sentido de circulación,
 * límites de velocidad generales y teléfono de emergencias.
 * Es una tabla propia, reducida a países habituales; el resto usa valores
 * métricos sin límites concretos.
 */
data class CountryRules(
    val code: String,
    val name: String,
    val metric: Boolean,
    val rightHandTraffic: Boolean,
    val urbanLimit: Int?,
    val ruralLimit: Int?,
    val motorwayLimit: Int?,
    val emergency: String,
) {
    val speedUnit: String get() = if (metric) "km/h" else "mph"

    fun speedInUnit(kmPerHour: Float): Int =
        if (metric) kmPerHour.roundToInt() else (kmPerHour / 1.609344f).roundToInt()

    fun limitInUnit(kmPerHour: Int): Int =
        if (metric) kmPerHour else (kmPerHour / 1.609344f).roundToInt()

    /** Texto breve, por ejemplo "50/90/120 km/h" o "25/45/70 mph". */
    fun limitsSummary(): String {
        val values = listOfNotNull(urbanLimit, ruralLimit, motorwayLimit).map { limitInUnit(it) }
        if (values.isEmpty()) return "sin datos"
        return values.joinToString("/") + " " + speedUnit
    }

    val circulationLabel: String
        get() = if (rightHandTraffic) "por la derecha" else "por la izquierda"

    companion object {
        private fun limits(
            code: String,
            name: String,
            metric: Boolean = true,
            right: Boolean = true,
            urban: Int? = 50,
            rural: Int? = 90,
            motorway: Int? = 120,
            emergency: String = "112",
        ) = CountryRules(
            code = code,
            name = name,
            metric = metric,
            rightHandTraffic = right,
            urbanLimit = urban,
            ruralLimit = rural,
            motorwayLimit = motorway,
            emergency = emergency,
        )

        val WORLD = CountryRules(
            code = "XX",
            name = "Internacional",
            metric = true,
            rightHandTraffic = true,
            urbanLimit = null,
            ruralLimit = null,
            motorwayLimit = null,
            emergency = "112",
        )

        private val BY_CODE: Map<String, CountryRules> = listOf(
            limits("es", "España", urban = 50, rural = 90, motorway = 120, emergency = "112"),
            limits("us", "Estados Unidos", metric = false, urban = 40, rural = 72, motorway = 113, emergency = "911"),
            limits("gb", "Reino Unido", metric = false, urban = 48, rural = 97, motorway = 113, emergency = "999"),
            limits("fr", "Francia", urban = 50, rural = 80, motorway = 130, emergency = "112"),
            limits("de", "Alemania", urban = 50, rural = 100, motorway = 130, emergency = "112"),
            limits("it", "Italia", urban = 50, rural = 90, motorway = 130, emergency = "112"),
            limits("pt", "Portugal", urban = 50, rural = 90, motorway = 120, emergency = "112"),
            limits("mx", "México", urban = 40, rural = 80, motorway = 110, emergency = "911"),
            limits("ar", "Argentina", urban = 40, rural = 80, motorway = 130, emergency = "911"),
            limits("ca", "Canadá", urban = 50, rural = 80, motorway = 100, emergency = "911"),
            limits("au", "Australia", urban = 50, rural = 100, motorway = 110, emergency = "000"),
            limits("br", "Brasil", urban = 40, rural = 70, motorway = 110, emergency = "190"),
            limits("nl", "Países Bajos", urban = 50, rural = 80, motorway = 100, emergency = "112"),
            limits("be", "Bélgica", urban = 50, rural = 70, motorway = 120, emergency = "112"),
            limits("ch", "Suiza", urban = 50, rural = 80, motorway = 120, emergency = "112"),
            limits("at", "Austria", urban = 50, rural = 100, motorway = 130, emergency = "112"),
            limits("ie", "Irlanda", urban = 50, rural = 80, motorway = 120, emergency = "999"),
            limits("se", "Suecia", urban = 50, rural = 70, motorway = 110, emergency = "112"),
            limits("no", "Noruega", urban = 50, rural = 80, motorway = 110, emergency = "112"),
            limits("dk", "Dinamarca", urban = 50, rural = 80, motorway = 130, emergency = "112"),
            limits("pl", "Polonia", urban = 50, rural = 90, motorway = 140, emergency = "112"),
            limits("jp", "Japón", right = false, urban = 40, rural = 60, motorway = 100, emergency = "110"),
        ).associateBy { it.code }

        fun forCode(code: String?): CountryRules {
            val key = code?.trim()?.lowercase().orEmpty()
            return BY_CODE[key] ?: WORLD
        }

        fun supportedCodes(): Set<String> = BY_CODE.keys
    }
}
