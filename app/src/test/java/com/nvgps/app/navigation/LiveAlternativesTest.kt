package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LiveAlternativesTest {
    @Test
    fun picksFasterAlternativeWithEnoughSaving() {
        val primary = route(minutes = 30.0, distanceKm = 20.0, hasToll = true)
        val alternative = route(minutes = 24.0, distanceKm = 21.0, hasToll = false, offset = 0.2)
        val slower = route(minutes = 33.0, distanceKm = 19.0, offset = 0.3)

        val best = bestLiveAlternative(primary, listOf(slower, alternative))

        assertNotNull(best)
        best!!
        assertTrueSame(alternative, best.route)
        assertEquals(360.0, best.timeSavedSeconds, 0.001)
        assertEquals(1000.0, best.distanceDeltaMeters, 0.001)
        assertEquals(RouteVariantKind.ECONOMICAL, best.variantKind)
    }

    @Test
    fun ignoresSmallSavingsSlowerRoutesAndSameGeometry() {
        val primary = route(minutes = 20.0, distanceKm = 10.0)
        val smallSaving = route(minutes = 19.7, distanceKm = 10.0, offset = 0.2)
        val slower = route(minutes = 25.0, distanceKm = 9.0, offset = 0.3)
        val sameGeometry = primary.copy(durationSeconds = 10.0 * 60.0)

        assertNull(bestLiveAlternative(primary, listOf(smallSaving, slower)))
        assertNull(bestLiveAlternative(primary, listOf(sameGeometry)))
        assertNull(bestLiveAlternative(primary, emptyList()))
    }

    @Test
    fun rejectsDetourThatAddsTooMuchDistance() {
        val primary = route(minutes = 30.0, distanceKm = 10.0)
        val longDetour = route(minutes = 15.0, distanceKm = 15.0, offset = 0.2)

        assertNull(bestLiveAlternative(primary, listOf(longDetour)))
    }

    @Test
    fun marksFerryAlternativeFromPrimary() {
        val primary = route(minutes = 40.0, distanceKm = 30.0, hasFerry = true)
        val alternative = route(minutes = 30.0, distanceKm = 31.0, offset = 0.2)

        val best = bestLiveAlternative(primary, listOf(alternative))

        assertNotNull(best)
        assertEquals(RouteVariantKind.ALTERNATIVE, best!!.variantKind)
        assertEquals(600.0, best.timeSavedSeconds, 0.001)
    }

    private fun assertTrueSame(expected: RouteResult, actual: RouteResult) {
        assertEquals(expected.geometry, actual.geometry)
    }

    private fun route(
        minutes: Double,
        distanceKm: Double,
        hasToll: Boolean = false,
        hasFerry: Boolean = false,
        offset: Double = 0.0,
    ): RouteResult = RouteResult(
        geometry = listOf(LatLng(19.0 + offset, -99.0), LatLng(19.1 + offset, -99.1)),
        steps = emptyList(),
        distanceMeters = distanceKm * 1000.0,
        durationSeconds = minutes * 60.0,
        hasToll = hasToll,
        hasFerry = hasFerry,
    )
}
