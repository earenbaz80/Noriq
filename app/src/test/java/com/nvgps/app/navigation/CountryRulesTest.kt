package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun countryHasAlcoholTimezoneAndPrefix() {
        val spain = CountryRules.forCode("es")
        assertEquals("0,5 g/l", spain.alcoholLabel())
        assertEquals("Europe/Madrid", spain.timeZone)
        assertEquals(listOf("Europe/Madrid", "Atlantic/Canary"), spain.timeZones)
        assertEquals(1, spain.extraTimeZoneCount)
        assertTrue(spain.daylightSaving)
        assertEquals("+34", spain.phonePrefix)

        val sweden = CountryRules.forCode("se")
        assertEquals("0,2 g/l", sweden.alcoholLabel())
        assertEquals("+46", sweden.phonePrefix)

        val brazil = CountryRules.forCode("br")
        assertEquals("0,0 g/l", brazil.alcoholLabel())
        assertFalse(brazil.daylightSaving)
        assertEquals("+55", brazil.phonePrefix)

        val japan = CountryRules.forCode("jp")
        assertEquals("Asia/Tokyo", japan.timeZone)
        assertFalse(japan.daylightSaving)
        assertEquals("+81", japan.phonePrefix)

        assertNull(CountryRules.WORLD.alcoholLabel())
        assertNull(CountryRules.WORLD.timeZone)
        assertEquals(0, CountryRules.WORLD.extraTimeZoneCount)
        assertNull(CountryRules.WORLD.phonePrefix)
    }

    @Test
    fun multiZoneCountriesListCapitalAndOthers() {
        val expected = mapOf(
            "us" to "America/New_York",
            "ca" to "America/Toronto",
            "au" to "Australia/Sydney",
            "br" to "America/Sao_Paulo",
            "mx" to "America/Mexico_City",
            "ar" to "America/Argentina/Buenos_Aires",
        )
        expected.forEach { (code, capital) ->
            val rules = CountryRules.forCode(code)
            assertEquals("$code capital", capital, rules.timeZone)
            assertTrue("$code more than one zone", rules.extraTimeZoneCount >= 1)
            assertEquals("$code zone count", rules.timeZones.size - 1, rules.extraTimeZoneCount)
            assertTrue("$code unique zones", rules.timeZones.distinct().size == rules.timeZones.size)
        }
        assertEquals(5, CountryRules.forCode("us").extraTimeZoneCount)
        assertTrue(CountryRules.forCode("us").timeZones.contains("America/Los_Angeles"))
        assertTrue(CountryRules.forCode("ca").timeZones.contains("America/Vancouver"))
        assertTrue(CountryRules.forCode("au").timeZones.contains("Australia/Perth"))
        assertTrue(CountryRules.forCode("br").timeZones.contains("America/Manaus"))
        assertTrue(CountryRules.forCode("mx").timeZones.contains("America/Tijuana"))
    }

    @Test
    fun singleZoneCountriesHaveNoExtras() {
        listOf("de", "it", "gb", "nl", "be", "ch", "at", "ie", "se", "no", "dk", "pl", "jp")
            .forEach { code ->
                val rules = CountryRules.forCode(code)
                assertEquals("$code zones", 1, rules.timeZones.size)
                assertEquals("$code extras", 0, rules.extraTimeZoneCount)
            }
    }

    @Test
    fun radarAlertRestrictionsMatchVerifiedLawsAndHaveSource() {
        val restricted = CountryRules.supportedCodes()
            .filterNot { CountryRules.forCode(it).radarAlertsAllowed }
            .toSet()
        assertEquals(setOf("fr", "de", "ch", "ie"), restricted)
        restricted.forEach { code ->
            val source = CountryRules.forCode(code).radarAlertsSource
            assertNotNull("$code source", source)
            assertTrue("$code https source", source!!.startsWith("https://"))
        }
        assertTrue(CountryRules.forCode("at").radarAlertsAllowed)
        assertTrue(CountryRules.forCode("no").radarAlertsAllowed)
        assertTrue(CountryRules.WORLD.radarAlertsAllowed)
        assertNull(CountryRules.WORLD.radarAlertsSource)
    }

    @Test
    fun radarAlertModeDependsOnCountryPolicy() {
        assertEquals(RadarAlertMode.ZONE, CountryRules.forCode("fr").radarAlertMode)
        assertEquals(RadarAlertMode.OFF, CountryRules.forCode("de").radarAlertMode)
        assertEquals(RadarAlertMode.OFF, CountryRules.forCode("ch").radarAlertMode)
        assertEquals(RadarAlertMode.OFF, CountryRules.forCode("ie").radarAlertMode)
        assertEquals(RadarAlertMode.FULL, CountryRules.forCode("es").radarAlertMode)
        assertEquals(RadarAlertMode.FULL, CountryRules.WORLD.radarAlertMode)
    }

    @Test
    fun everyCountryHasCompleteExtras() {
        CountryRules.supportedCodes().forEach { code ->
            val rules = CountryRules.forCode(code)
            assertNotNull("$code alcohol", rules.alcoholLimitGramsPerLiter)
            assertTrue("$code timezone", !rules.timeZone.isNullOrBlank())
            assertTrue("$code prefix", rules.phonePrefix?.startsWith("+") == true)
        }
    }
}
