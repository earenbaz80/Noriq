package com.nvgps.app

import org.junit.Assert.assertEquals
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
}
