package com.nvgps.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsMarkerTest {
    @Test
    fun normalizeMarkerKeepsKnownStylesAndFallsBackToAuto() {
        assertEquals(AppSettings.MARKER_ARROW, AppSettings.normalizeMarker("arrow"))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.normalizeMarker("car"))
        assertEquals(AppSettings.MARKER_MOTORCYCLE, AppSettings.normalizeMarker("motorcycle"))
        assertEquals(AppSettings.MARKER_BICYCLE, AppSettings.normalizeMarker("bicycle"))
        assertEquals(AppSettings.MARKER_SCOOTER, AppSettings.normalizeMarker("scooter"))
        assertEquals(AppSettings.MARKER_TRANSIT, AppSettings.normalizeMarker("transit"))
        assertEquals(AppSettings.MARKER_HIKING, AppSettings.normalizeMarker("hiking"))
        assertEquals(AppSettings.MARKER_PERSON, AppSettings.normalizeMarker("person"))
        assertEquals(AppSettings.PROFILE_CAR, AppSettings.normalizeProfile("car"))
        assertEquals(AppSettings.PROFILE_TRANSIT, AppSettings.normalizeProfile("transit"))
        assertEquals(AppSettings.MARKER_DOT, AppSettings.normalizeMarker("dot"))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.normalizeMarker(null))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.normalizeMarker(""))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.normalizeMarker("unknown"))
    }

    @Test
    fun resolveMarkerStyleUsesProfileWhenAuto() {
        assertEquals(AppSettings.MARKER_CAR, AppSettings.resolveMarkerStyle("auto", "car"))
        assertEquals(AppSettings.MARKER_MOTORCYCLE, AppSettings.resolveMarkerStyle("auto", "motorcycle"))
        assertEquals(AppSettings.MARKER_BICYCLE, AppSettings.resolveMarkerStyle("auto", "bicycle"))
        assertEquals(AppSettings.MARKER_PERSON, AppSettings.resolveMarkerStyle("auto", "pedestrian"))
        assertEquals(AppSettings.MARKER_HIKING, AppSettings.resolveMarkerStyle("auto", "hiking"))
        assertEquals(AppSettings.MARKER_TRANSIT, AppSettings.resolveMarkerStyle("auto", "transit"))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.resolveMarkerStyle(null, null))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.resolveMarkerStyle("auto", "unknown"))
    }

    @Test
    fun resolveMapMarkerStyleShowsArrowUntilNavigationStarts() {
        assertEquals(AppSettings.MARKER_ARROW, AppSettings.resolveMapMarkerStyle("auto", "car", false))
        assertEquals(AppSettings.MARKER_ARROW, AppSettings.resolveMapMarkerStyle("auto", "transit", false))
        assertEquals(AppSettings.MARKER_ARROW, AppSettings.resolveMapMarkerStyle(null, null, false))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.resolveMapMarkerStyle("auto", "car", true))
        assertEquals(AppSettings.MARKER_TRANSIT, AppSettings.resolveMapMarkerStyle("auto", "transit", true))
        assertEquals(AppSettings.MARKER_PERSON, AppSettings.resolveMapMarkerStyle("auto", "pedestrian", true))
        assertEquals(AppSettings.MARKER_TRANSIT, AppSettings.resolveMapMarkerStyle("transit", "car", false))
        assertEquals(AppSettings.MARKER_DOT, AppSettings.resolveMapMarkerStyle("dot", "car", false))
    }

    @Test
    fun resolveMarkerStyleKeepsFixedMarkerRegardlessOfProfile() {
        assertEquals(AppSettings.MARKER_ARROW, AppSettings.resolveMarkerStyle("arrow", "pedestrian"))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.resolveMarkerStyle("car", "motorcycle"))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.resolveMarkerStyle("car", "pedestrian"))
        assertEquals(AppSettings.MARKER_MOTORCYCLE, AppSettings.resolveMarkerStyle("motorcycle", "pedestrian"))
        assertEquals(AppSettings.MARKER_BICYCLE, AppSettings.resolveMarkerStyle("bicycle", "car"))
        assertEquals(AppSettings.MARKER_SCOOTER, AppSettings.resolveMarkerStyle("scooter", "bicycle"))
        assertEquals(AppSettings.MARKER_TRANSIT, AppSettings.resolveMarkerStyle("transit", "car"))
        assertEquals(AppSettings.MARKER_HIKING, AppSettings.resolveMarkerStyle("hiking", "motorcycle"))
        assertEquals(AppSettings.MARKER_PERSON, AppSettings.resolveMarkerStyle("person", "car"))
        assertEquals(AppSettings.MARKER_DOT, AppSettings.resolveMarkerStyle("dot", "pedestrian"))
    }

    @Test
    fun syncMarkerWithProfileFixesMismatchedProfileIconsOnLaunch() {
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.syncMarkerWithProfile("car", "motorcycle"))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.syncMarkerWithProfile("motorcycle", "car"))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.syncMarkerWithProfile("bicycle", "pedestrian"))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.syncMarkerWithProfile("hiking", "car"))
        assertEquals(AppSettings.MARKER_CAR, AppSettings.syncMarkerWithProfile("car", "car"))
        assertEquals(AppSettings.MARKER_MOTORCYCLE, AppSettings.syncMarkerWithProfile("motorcycle", "motorcycle"))
        assertEquals(AppSettings.MARKER_AUTO, AppSettings.syncMarkerWithProfile("auto", "motorcycle"))
        assertEquals(AppSettings.MARKER_ARROW, AppSettings.syncMarkerWithProfile("arrow", "motorcycle"))
        assertEquals(AppSettings.MARKER_DOT, AppSettings.syncMarkerWithProfile("dot", "car"))
        assertEquals(AppSettings.MARKER_SCOOTER, AppSettings.syncMarkerWithProfile("scooter", "pedestrian"))
    }

    @Test
    fun markerFollowsProfileForAutoAndProfileIcons() {
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_AUTO))
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_CAR))
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_MOTORCYCLE))
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_BICYCLE))
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_TRANSIT))
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_HIKING))
        assertTrue(AppSettings.markerFollowsProfile(AppSettings.MARKER_PERSON))
        assertTrue(AppSettings.markerFollowsProfile(null))
        assertFalse(AppSettings.markerFollowsProfile(AppSettings.MARKER_ARROW))
        assertFalse(AppSettings.markerFollowsProfile(AppSettings.MARKER_DOT))
        assertFalse(AppSettings.markerFollowsProfile(AppSettings.MARKER_SCOOTER))
    }
}
