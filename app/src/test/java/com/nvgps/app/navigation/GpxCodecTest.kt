package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GpxCodecTest {
    private fun sampleRoute() = RouteResult(
        geometry = listOf(
            LatLng(40.4168, -3.7038),
            LatLng(40.4200, -3.7000),
            LatLng(40.4300, -3.6900),
        ),
        steps = emptyList(),
        distanceMeters = 1800.0,
        durationSeconds = 200.0,
    )

    @Test
    fun exportWritesValidGpxAndEscapesName() {
        val xml = GpxCodec.exportGpx(sampleRoute(), "Ruta <Madrid> & \"centro\"")
        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"))
        assertTrue(xml.contains("<gpx version=\"1.1\" creator=\"Noriq\""))
        assertTrue(xml.contains("<name>Ruta &lt;Madrid&gt; &amp; &quot;centro&quot;</name>"))
        assertTrue(xml.contains("<trkpt lat=\"40.416800\" lon=\"-3.703800\"></trkpt>"))
        val parsed = GpxCodec.parse(xml)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.points.size)
        assertEquals("Ruta <Madrid> & \"centro\"", parsed.name)
        assertEquals(40.4168, parsed.points[0].latitude, 1e-6)
        assertEquals(-3.7038, parsed.points[0].longitude, 1e-6)
    }

    @Test
    fun exportUsesDefaultNameAndHandlesEmptyGeometry() {
        val xml = GpxCodec.exportGpx(
            RouteResult(emptyList(), emptyList(), 0.0, 0.0),
            "   ",
        )
        assertTrue(xml.contains("<name>Ruta Noriq</name>"))
        assertTrue(xml.contains("<trkseg>"))
    }

    @Test
    fun parseAcceptsRoutePointsAndWaypoints() {
        val rte = """
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>Ruta en coche</name>
                <rtept lat="40.1" lon="-3.1"/>
                <rtept lat="40.2" lon="-3.2"/>
                <rtept lat="40.3" lon="-3.3"/>
              </rte>
            </gpx>
        """.trimIndent()
        val track = GpxCodec.parse(rte)
        assertNotNull(track)
        assertEquals("Ruta en coche", track!!.name)
        assertEquals(3, track.points.size)

        val wpts = """
            <gpx version="1.1">
              <wpt lat="40.1" lon="-3.1"/>
              <wpt lat="40.2" lon="-3.2"/>
            </gpx>
        """.trimIndent()
        assertEquals(2, GpxCodec.parse(wpts)!!.points.size)
    }

    @Test
    fun parseRejectsInvalidAndDangerousXml() {
        assertNull(GpxCodec.parse(""))
        assertNull(GpxCodec.parse("   "))
        assertNull(GpxCodec.parse("no es xml"))
        assertNull(GpxCodec.parse("<gpx><trk><trkseg></trkseg></trk></gpx>"))
        assertNull(GpxCodec.parse("<gpx><trk><trkseg><trkpt lat=\"999\" lon=\"0\"/></trkseg></trk></gpx>"))
        assertNull(GpxCodec.parse("<gpx><trk><trkseg><trkpt lat=\"40.1\" lon=\"-3.1\"/></trkseg></trk></gpx>"))
        val doctype = """
            <?xml version="1.0"?>
            <!DOCTYPE gpx [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <gpx><trk><trkseg><trkpt lat="40.1" lon="-3.1"/><trkpt lat="40.2" lon="-3.2"/></trkseg></trk></gpx>
        """.trimIndent()
        assertNull(GpxCodec.parse(doctype))
    }

    @Test
    fun toRouteBuildsNavigableRoute() {
        val track = GpxTrack(
            name = "Paseo",
            points = listOf(LatLng(40.0, -3.0), LatLng(40.01, -3.0)),
        )
        val route = GpxCodec.toRoute(track)
        assertTrue(route.isImported)
        assertEquals(2, route.geometry.size)
        assertEquals(2, route.steps.size)
        assertEquals("Sigue la ruta importada.", route.steps[0].instruction)
        assertEquals("Llegada a tu destino.", route.steps[1].instruction)
        assertEquals(4, route.steps[1].type)
        assertTrue(abs(route.distanceMeters - 1111.95) < 5.0)
        val expectedDuration = route.distanceMeters / (50_000.0 / 3600.0)
        assertEquals(expectedDuration, route.durationSeconds, 0.01)
        assertEquals(route.distanceMeters, route.steps[0].lengthMeters, 0.01)
        assertFalse(route.steps[0].instruction.isBlank())
    }
}
