package com.nvgps.app.ui

import com.nvgps.app.navigation.NavigationGuidance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NextTurnBlinkTest {
    private fun guidance(
        distance: Double,
        isFinalStep: Boolean = false,
        arrived: Boolean = false,
    ) = NavigationGuidance(
        instruction = "Gira a la derecha",
        maneuverType = 1,
        distanceToManeuverMeters = distance,
        remainingDistanceMeters = distance + 500.0,
        remainingDurationSeconds = 60.0,
        distanceFromRouteMeters = 0.0,
        routeBearing = 0.0,
        isFinalStep = isFinalStep,
        arrived = arrived,
        offRoute = false,
    )

    @Test
    fun staysSteadyFarFromTheManeuver() {
        assertFalse(nextTurnBlinks(guidance(500.0)))
        assertFalse(nextTurnBlinks(guidance(NEXT_TURN_BLINK_METERS + 0.1)))
    }

    @Test
    fun blinksWhenTheManeuverIsCloseOrImminent() {
        assertTrue(nextTurnBlinks(guidance(NEXT_TURN_BLINK_METERS)))
        assertTrue(nextTurnBlinks(guidance(25.0)))
        assertTrue(nextTurnBlinks(guidance(0.0)))
    }

    @Test
    fun doesNotBlinkAtArrivalOrOnTheFinalStep() {
        assertFalse(nextTurnBlinks(guidance(5.0, isFinalStep = true)))
        assertFalse(nextTurnBlinks(guidance(5.0, arrived = true)))
    }
}
