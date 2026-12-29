package com.nvgps.app.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineSearchTest {
    private val places = listOf(
        OfflinePlace("Café Central", "Cafetería · Madrid", 40.4168, -3.7038),
        OfflinePlace("Farmacia Real", "Farmacia · Madrid", 40.4170, -3.7040),
        OfflinePlace("Calle Mayor", "Calle · Madrid", 40.4155, -3.7045),
        OfflinePlace("Central Park", "Parque · Nueva York", 40.7829, -73.9654),
        OfflinePlace("Estación Central", "Estación · Madrid", 40.4160, -3.7020),
    )

    @Test
    fun searchesIgnoringCaseAndAccents() {
        val results = OfflineSearch.search(places, "cafe central")
        assertEquals(1, results.size)
        assertEquals("Café Central", results.first().name)
        assertEquals("Cafetería · Madrid", results.first().displayName)
    }

    @Test
    fun matchesAllTokensInNameAndDisplayName() {
        val results = OfflineSearch.search(places, "farmacia madrid")
        assertEquals(listOf("Farmacia Real"), results.map { it.name })
    }

    @Test
    fun ranksNamePrefixBeforeNameContainsAndDisplayMatches() {
        val results = OfflineSearch.search(places, "central")
        assertEquals(3, results.size)
        assertEquals("Central Park", results[0].name)
        assertEquals("Café Central", results[1].name)
        assertEquals("Estación Central", results[2].name)
    }

    @Test
    fun returnsEmptyForUnknownOrBlankQueries() {
        assertTrue(OfflineSearch.search(places, "zzzz").isEmpty())
        assertTrue(OfflineSearch.search(places, "   ").isEmpty())
    }

    @Test
    fun normalizesAccentsAndPunctuation() {
        assertEquals("estacion central", OfflineSearch.normalize("  Estación   Central "))
        assertEquals("a b", OfflineSearch.normalize("¡A, B!"))
    }

    @Test
    fun deduplicatesSamePlaceFromDifferentZones() {
        val duplicated = places + OfflinePlace("Café Central", "Cafetería · Madrid", 40.4168, -3.7038)
        val results = OfflineSearch.search(duplicated, "cafe central")
        assertEquals(1, results.size)
    }
}
