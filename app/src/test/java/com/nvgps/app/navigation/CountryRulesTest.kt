package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CountryRulesTest {
    @Test
    fun spainUsesMetricAnd112() {
        val rules = CountryRules.forCode("es")
        assertEquals("España", rules.name)
        assertTrue(rules.metric)
        assertTrue(rules.rightHandTraffic)
        assertEquals("km/h", rules.speedUnit)
        assertEquals("112", rules.emergency)
        assertEquals("50/90/120 km/h", rules.limitsSummary())
        assertEquals("por la derecha", rules.circulationLabel)
        assertEquals(50, rules.limitInUnit(50))
        assertEquals(125, rules.speedInUnit(125.4f))
    }

    @Test
    fun unitedStatesUsesImperialAnd911() {
        val rules = CountryRules.forCode(" US ")
        assertEquals("Estados Unidos", rules.name)
        assertFalse(rules.metric)
        assertEquals("mph", rules.speedUnit)
        assertEquals("911", rules.emergency)
        assertEquals("25/45/70 mph", rules.limitsSummary())
        assertEquals(70, rules.limitInUnit(113))
        assertEquals(65, rules.speedInUnit(104.6f))
    }

    @Test
    fun unitedKingdomSubtleImpLimits() {
        val rules = CountryRules.forCode("gb")
        assertFalse(rules.metric)
        assertEquals("999", rules.emergency)
        assertEquals("30/60/70 mph", rules.limitsSummary())
    }

    @Test
    fun japanDrivesOnLeft() {
        val rules = CountryRules.forCode("JP")
        assertEquals("Japón", rules.name)
        assertFalse(rules.rightHandTraffic)
        assertEquals("por la izquierda", rules.circulationLabel)
        assertEquals("110", rules.emergency)
    }

    @Test
    fun unknownCodeFallsBackToWorld() {
        assertEquals(CountryRules.WORLD, CountryRules.forCode("zz"))
        assertEquals(CountryRules.WORLD, CountryRules.forCode(null))
        assertEquals(CountryRules.WORLD, CountryRules.forCode(""))
        assertEquals("Internacional", CountryRules.WORLD.name)
        assertEquals("sin datos", CountryRules.WORLD.limitsSummary())
        assertTrue(CountryRules.WORLD.metric)
    }

    @Test
    fun tableHasExpectedCountries() {
        val codes = CountryRules.supportedCodes()
        assertEquals(22, codes.size)
        listOf("es", "us", "gb", "fr", "de", "it", "pt", "mx", "ar", "ca", "au", "br", "jp")
            .forEach { code -> assertNotNull(CountryRules.forCode(code)) }
        assertTrue(CountryRules.forCode("mx").emergency.isNotBlank())
        assertTrue(CountryRules.forCode("br").emergency == "190")
    }
}
