package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class VoiceTemplatesTest {
    private fun step(
        instruction: String = "Gira a la derecha",
        alert: String? = null,
        pre: String? = null,
        succinct: String? = null,
    ) = RouteStep(
        type = 12,
        instruction = instruction,
        streetName = null,
        startDistanceMeters = 0.0,
        endDistanceMeters = 0.0,
        lengthMeters = 0.0,
        timeSeconds = 0.0,
        verbalAlert = alert,
        verbalPre = pre,
        verbalSuccinct = succinct,
    )

    @Test
    fun localeSelectsSpanishVariant() {
        assertEquals(SpanishVariant.SPAIN, VoiceTemplates.forLocale(Locale.forLanguageTag("es-ES")).variant)
        assertEquals(SpanishVariant.SPAIN, VoiceTemplates.forLocale(Locale.forLanguageTag("es-MX")).variant)
        assertEquals(SpanishVariant.UNITED_STATES, VoiceTemplates.forLocale(Locale.forLanguageTag("es-US")).variant)
        assertEquals("es-US", VoiceTemplates.ttsLocale(SpanishVariant.UNITED_STATES).toLanguageTag())
        assertEquals("es-ES", VoiceTemplates.ttsLocale(SpanishVariant.SPAIN).toLanguageTag())
    }

    @Test
    fun spainDistancesUseMetersAndKilometers() {
        val templates = VoiceTemplates(SpanishVariant.SPAIN)
        assertEquals("10 metros", templates.distancePhrase(5.0))
        assertEquals("50 metros", templates.distancePhrase(48.0))
        assertEquals("90 metros", templates.distancePhrase(88.0))
        assertEquals("350 metros", templates.distancePhrase(350.0))
        assertEquals("800 metros", templates.distancePhrase(800.0))
        assertEquals("1 kilómetro", templates.distancePhrase(995.0))
        assertEquals("1,5 kilómetros", templates.distancePhrase(1500.0))
        assertEquals("12 kilómetros", templates.distancePhrase(12000.0))
    }

    @Test
    fun unitedStatesDistancesUseFeetAndMiles() {
        val templates = VoiceTemplates(SpanishVariant.UNITED_STATES)
        assertEquals("50 pies", templates.distancePhrase(10.0))
        assertEquals("350 pies", templates.distancePhrase(100.0))
        assertEquals("0,2 millas", templates.distancePhrase(300.0))
        assertEquals("1,6 millas", templates.distancePhrase(2500.0))
        assertEquals("12 millas", templates.distancePhrase(20000.0))
    }

    @Test
    fun earlyPrepareApproachUseVerbalFields() {
        val templates = VoiceTemplates(SpanishVariant.SPAIN)
        val target = step(
            instruction = "Gira a la derecha",
            alert = "Cruce a la derecha",
            pre = "Gira a la derecha en la calle Mayor",
            succinct = "Gira a la derecha",
        )
        assertEquals("En 800 metros, cruce a la derecha", templates.early(800.0, target))
        assertEquals("En 300 metros, gira a la derecha en la calle Mayor", templates.prepare(300.0, target))
        assertEquals("En 50 metros, gira a la derecha en la calle Mayor", templates.approach(50.0, target))
        assertEquals("Gira a la derecha", templates.immediate(target))
    }

    @Test
    fun templatesFallBackToInstructionWhenVerbalIsMissing() {
        val templates = VoiceTemplates(SpanishVariant.SPAIN)
        val target = step(instruction = "Incorpórate a la autopista")
        assertEquals("En 500 metros, incorpórate a la autopista", templates.early(500.0, target))
        assertEquals("Incorpórate a la autopista", templates.immediate(target))
        assertTrue(templates.early(500.0, target).contains("autopista"))
    }

    @Test
    fun overspeedPhrasesUseMetricAndImperialLimits() {
        val spain = VoiceTemplates(SpanishVariant.SPAIN)
        assertEquals("Exceso de velocidad. Límite 50 km/h.", spain.overspeed(50))
        assertEquals("Exceso de velocidad.", spain.overspeed(null))
        val usa = VoiceTemplates(SpanishVariant.UNITED_STATES)
        assertEquals("Exceso de velocidad. Límite 31 mph.", usa.overspeed(50))
    }

    @Test
    fun startLaneArrivedAndReroutePhrases() {
        val templates = VoiceTemplates(SpanishVariant.SPAIN)
        assertEquals("Navegación iniciada. Sal hacia el norte.", templates.start("Sal hacia el norte."))
        assertEquals("Ruta recalculada.", templates.start("", "Ruta recalculada."))
        assertEquals("Carril: izquierda", templates.lane("izquierda"))
        assertEquals("Mantente en el carril indicado.", templates.lane("  "))
        assertEquals("Has llegado a tu destino.", templates.arrived())
        assertEquals("Recalculando ruta.", templates.rerouting())
    }

    @Test
    fun radarTypesAndAverageZonesUseOwnPhrases() {
        val templates = VoiceTemplates(SpanishVariant.SPAIN)
        assertEquals(
            "Radar móvil a 200 metros. Límite 50 km/h.",
            templates.radar(200.0, 50, SpeedCameraType.MOBILE),
        )
        assertEquals(
            "Cámara de semáforo a 100 metros.",
            templates.radar(100.0, null, SpeedCameraType.RED_LIGHT),
        )
        assertEquals(
            "Entras en un tramo de velocidad media. Límite 60 km/h.",
            templates.averageSpeedZoneEntry(60),
        )
        assertEquals(
            "Entras en un tramo de velocidad media.",
            templates.averageSpeedZoneEntry(null),
        )
        assertEquals("Sales del tramo de velocidad media.", templates.averageSpeedZoneExit())
        val usa = VoiceTemplates(SpanishVariant.UNITED_STATES)
        assertEquals(
            "Entras en un tramo de velocidad media. Límite 37 mph.",
            usa.averageSpeedZoneEntry(60),
        )
    }
}
