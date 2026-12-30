package com.nvgps.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverspeedAlertTest {
    @Test
    fun alertsWhenSpeedGoesOverLimit() {
        assertTrue(isOverspeed(95f, 60, true))
        assertTrue(isOverspeed(65f, 60, true))
    }

    @Test
    fun staysQuietAtOrNearLimit() {
        assertFalse(isOverspeed(60f, 60, true))
        assertFalse(isOverspeed(63f, 60, true))
        assertFalse(isOverspeed(64f, 60, true))
    }

    @Test
    fun ignoresMissingLimitAndDisabledAlert() {
        assertFalse(isOverspeed(95f, null, true))
        assertFalse(isOverspeed(95f, 0, true))
        assertFalse(isOverspeed(95f, 60, false))
    }

    @Test
    fun marginChangesWhenAlertStarts() {
        assertFalse(isOverspeed(66f, 60, true, marginPercent = 10))
        assertTrue(isOverspeed(68f, 60, true, marginPercent = 10))
        assertFalse(isOverspeed(69f, 60, true, marginPercent = 15))
        assertTrue(isOverspeed(71f, 60, true, marginPercent = 15))
    }
}
