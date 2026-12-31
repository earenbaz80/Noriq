package com.nvgps.app.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmNotesApiTest {
    @Test
    fun buildsNotesUrlWithCoordinatesAndEncodedText() {
        val url = OsmNotesApi.buildUrl(
            latitude = 40.4168,
            longitude = -3.7038,
            text = "Límite de velocidad incorrecto: 50 km/h",
        )
        assertTrue(
            url.startsWith(
                "https://api.openstreetmap.org/api/0.6/notes?lat=40.4168&lon=-3.7038&text=",
            ),
        )
        assertTrue(url.contains("L%C3%ADmite+de+velocidad+incorrecto%3A+50+km%2Fh"))
    }

    @Test
    fun rejectsEmptyTextAndInvalidCoordinates() {
        assertFalse(OsmNotesApi.report(40.4168, -3.7038, "   "))
        assertFalse(OsmNotesApi.report(Double.NaN, -3.7038, "Límite incorrecto"))
        assertFalse(OsmNotesApi.report(40.4168, Double.POSITIVE_INFINITY, "Límite incorrecto"))
        assertFalse(OsmNotesApi.report(120.0, -3.7038, "Límite incorrecto"))
        assertFalse(OsmNotesApi.report(40.4168, -200.0, "Límite incorrecto"))
    }
}
