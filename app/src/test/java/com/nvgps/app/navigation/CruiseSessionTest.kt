package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CruiseSessionTest {
    private val templates = VoiceTemplates(SpanishVariant.SPAIN)
    private val origin = LatLng(40.0, -3.7)

    private fun north(meters: Double): LatLng =
        LatLng(origin.latitude + meters / 111_320.0, origin.longitude)

    private fun east(meters: Double): LatLng =
        LatLng(origin.latitude, origin.longitude + meters / (111_320.0 * 0.766))

    private fun way(
        id: Long,
        nodes: List<LatLng>,
        forward: Int? = null,
        backward: Int? = null,
        name: String? = null,
    ): OsmWay {
        val tags = HashMap<String, String>()
        tags["highway"] = "primary"
        forward?.let { tags["maxspeed:forward"] = it.toString() }
        backward?.let { tags["maxspeed:backward"] = it.toString() }
        name?.let { tags["name"] = it }
        return OsmWay(id = id, tags = tags, nodes = nodes)
    }

    @Test
    fun showsSpeedLimitAccordingToTravelDirection() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(120.0)), 50, 30)),
            ),
        )

        val forward = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 10f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )
        assertEquals(50, forward.guidance.speedLimitKmh)
        assertTrue(forward.guidance.hasData)

        val message = forward.announcements.singleOrNull { it.phase == VoicePhase.SPEED_LIMIT }
        assertNotNull(message)
        assertEquals("Límite 50 km/h.", message!!.text)

        val backward = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 10f,
            bearingDegrees = 180f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )
        assertEquals(30, backward.guidance.speedLimitKmh)
        assertEquals(
            "Límite 30 km/h.",
            backward.announcements.single { it.phase == VoicePhase.SPEED_LIMIT }.text,
        )
    }

    @Test
    fun announcesSpeedLimitOnlyWhenItChanges() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(
                    way(1L, listOf(north(0.0), north(150.0)), 50, 50),
                    way(2L, listOf(north(150.0), north(320.0)), 30, 30),
                ),
            ),
        )

        fun fix(meters: Double) = session.update(
            latitude = north(meters).latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 10f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )

        val first = fix(10.0)
        assertEquals(50, first.guidance.speedLimitKmh)
        assertEquals(1, first.announcements.count { it.phase == VoicePhase.SPEED_LIMIT })

        val repeated = fix(50.0)
        assertEquals(50, repeated.guidance.speedLimitKmh)
        assertTrue(repeated.announcements.none { it.phase == VoicePhase.SPEED_LIMIT })

        val changed = fix(220.0)
        assertEquals(30, changed.guidance.speedLimitKmh)
        assertEquals(
            "Límite 30 km/h.",
            changed.announcements.single { it.phase == VoicePhase.SPEED_LIMIT }.text,
        )
    }

    @Test
    fun announcesSpeedLimitAgainAfterGapWithoutLimit() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(
                    way(1L, listOf(north(0.0), north(40.0)), 50, 50),
                    way(2L, listOf(north(200.0), north(340.0)), 50, 50),
                ),
            ),
        )

        fun fix(meters: Double) = session.update(
            latitude = north(meters).latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 10f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )

        assertEquals(1, fix(10.0).announcements.count { it.phase == VoicePhase.SPEED_LIMIT })
        assertNull(fix(120.0).guidance.speedLimitKmh)
        val again = fix(220.0)
        assertEquals(50, again.guidance.speedLimitKmh)
        assertEquals(1, again.announcements.count { it.phase == VoicePhase.SPEED_LIMIT })
    }

    @Test
    fun warnsAboutSpeedCameraAheadOnlyOnce() {
        val session = CruiseSession(templates)
        val camera = SpeedCamera(
            id = 77L,
            latitude = north(200.0).latitude,
            longitude = origin.longitude,
            speedLimitKmh = 50,
        )
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(500.0)), 80, 80)),
                cameras = listOf(camera),
            ),
        )

        val first = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )
        assertEquals(200.0, first.guidance.radarDistanceMeters!!, 5.0)
        assertEquals(50, first.guidance.radarSpeedLimitKmh)
        val message = first.announcements.singleOrNull { it.phase == VoicePhase.RADAR }
        assertNotNull(message)
        assertEquals("Radar a 200 metros. Límite 50 km/h.", message!!.text)

        val second = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )
        assertTrue(second.announcements.none { it.phase == VoicePhase.RADAR })
        assertEquals(200.0, second.guidance.radarDistanceMeters!!, 5.0)
    }

    @Test
    fun ignoresCamerasBehindOrAwayFromTheRoad() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                cameras = listOf(
                    SpeedCamera(1L, north(200.0).latitude, origin.longitude, null, 50),
                    SpeedCamera(2L, east(300.0).latitude, east(300.0).longitude, null, 50),
                ),
            ),
        )

        val southbound = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 180f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )
        assertNull(southbound.guidance.radarDistanceMeters)
        assertTrue(southbound.guidance.nearbyCameras.isEmpty())

        val northbound = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )
        assertEquals(200.0, northbound.guidance.radarDistanceMeters!!, 5.0)
        assertEquals(1, northbound.guidance.nearbyCameras.size)
        assertEquals(1L, northbound.guidance.nearbyCameras.single().id)
    }

    @Test
    fun countryRestrictionDisablesRadarWarnings() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(300.0)), 50, 50)),
                cameras = listOf(
                    SpeedCamera(77L, north(200.0).latitude, origin.longitude, null, 50),
                ),
            ),
        )

        val update = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = false,
            announceSpeedLimit = true,
        )

        assertEquals(50, update.guidance.speedLimitKmh)
        assertNull(update.guidance.radarDistanceMeters)
        assertNull(update.guidance.radarSpeedLimitKmh)
        assertTrue(update.guidance.nearbyCameras.isEmpty())
        assertTrue(update.announcements.none { it.phase == VoicePhase.RADAR })

        assertFalse(CountryRules.forCode("de").radarAlertsAllowed)
        assertFalse(CountryRules.forCode("fr").radarAlertsAllowed)
        assertFalse(CountryRules.forCode("ch").radarAlertsAllowed)
        assertFalse(CountryRules.forCode("ie").radarAlertsAllowed)
        assertTrue(CountryRules.forCode("at").radarAlertsAllowed)
        assertTrue(CountryRules.forCode("es").radarAlertsAllowed)
        assertTrue(CountryRules.WORLD.radarAlertsAllowed)
    }

    @Test
    fun warnsWithCameraTypeWhenOsmProvidesIt() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                cameras = listOf(
                    SpeedCamera(
                        id = 88L,
                        latitude = north(200.0).latitude,
                        longitude = origin.longitude,
                        speedLimitKmh = 50,
                        type = SpeedCameraType.FIXED,
                    ),
                ),
            ),
        )

        val update = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )

        assertEquals(SpeedCameraType.FIXED, update.guidance.radarType)
        assertEquals(
            "Radar fijo a 200 metros. Límite 50 km/h.",
            update.announcements.single { it.phase == VoicePhase.RADAR }.text,
        )
    }

    @Test
    fun announcesAverageSpeedZoneEntryAndExit() {
        val session = CruiseSession(templates)
        val zone = AverageSpeedZone(
            id = "r1",
            path = listOf(north(100.0), north(300.0)),
            speedLimitKmh = 40,
            directional = true,
        )
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(500.0)), 50, 50)),
                averageSpeedZones = listOf(zone),
            ),
        )

        fun fix(meters: Double) = session.update(
            latitude = north(meters).latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )

        val approaching = fix(20.0)
        assertFalse(approaching.guidance.averageZoneActive)
        assertEquals(80.0, approaching.guidance.averageZoneDistanceMeters!!, 5.0)
        assertEquals(40, approaching.guidance.averageZoneSpeedLimitKmh)
        assertTrue(approaching.announcements.none { it.phase == VoicePhase.AVERAGE_SPEED_ZONE })

        val inside = fix(150.0)
        assertTrue(inside.guidance.averageZoneActive)
        assertEquals(40, inside.guidance.speedLimitKmh)
        val entry = inside.announcements.singleOrNull { it.phase == VoicePhase.AVERAGE_SPEED_ZONE }
        assertNotNull(entry)
        assertEquals(
            "Entras en un tramo de velocidad media. Límite 40 km/h.",
            entry!!.text,
        )
        assertTrue(inside.announcements.none { it.phase == VoicePhase.SPEED_LIMIT })

        val stillInside = fix(200.0)
        assertTrue(stillInside.guidance.averageZoneActive)
        assertTrue(stillInside.announcements.none { it.phase == VoicePhase.AVERAGE_SPEED_ZONE })

        val outside = fix(400.0)
        assertFalse(outside.guidance.averageZoneActive)
        assertEquals(50, outside.guidance.speedLimitKmh)
        val exit = outside.announcements.singleOrNull { it.phase == VoicePhase.AVERAGE_SPEED_ZONE }
        assertNotNull(exit)
        assertEquals("Sales del tramo de velocidad media.", exit!!.text)
    }

    @Test
    fun directionalAverageZoneIgnoresOppositeDirection() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                averageSpeedZones = listOf(
                    AverageSpeedZone(
                        id = "r1",
                        path = listOf(north(100.0), north(300.0)),
                        speedLimitKmh = 40,
                        directional = true,
                    ),
                ),
            ),
        )

        val update = session.update(
            latitude = north(150.0).latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 180f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )

        assertFalse(update.guidance.averageZoneActive)
        assertTrue(update.announcements.none { it.phase == VoicePhase.AVERAGE_SPEED_ZONE })
    }

    @Test
    fun restrictedCountrySuppressesAverageZoneWarnings() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                averageSpeedZones = listOf(
                    AverageSpeedZone(
                        id = "r1",
                        path = listOf(north(100.0), north(300.0)),
                        speedLimitKmh = 40,
                        directional = true,
                    ),
                ),
            ),
        )

        val update = session.update(
            latitude = north(150.0).latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = false,
            announceSpeedLimit = false,
        )

        assertEquals(40, update.guidance.speedLimitKmh)
        assertFalse(update.guidance.averageZoneActive)
        assertNull(update.guidance.averageZoneDistanceMeters)
        assertNull(update.guidance.averageZoneSpeedLimitKmh)
        assertTrue(update.announcements.none { it.phase == VoicePhase.AVERAGE_SPEED_ZONE })
        assertTrue(update.announcements.none { it.phase == VoicePhase.RADAR })
    }

    @Test
    fun zoneModeWarnsAboutApproximateDangerZoneOnly() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                cameras = listOf(
                    SpeedCamera(
                        id = 91L,
                        latitude = north(700.0).latitude,
                        longitude = origin.longitude,
                        speedLimitKmh = 50,
                        type = SpeedCameraType.FIXED,
                    ),
                ),
            ),
        )

        fun fix(meters: Double) = session.update(
            latitude = north(meters).latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 12f,
            bearingDegrees = 0f,
            radarAlertsAllowed = false,
            announceSpeedLimit = false,
            dangerZoneAlerts = true,
        )

        // El borde de la zona (radio 500 m) está a 200 m: sin punto, tipo ni límite.
        val approaching = fix(0.0)
        assertNull(approaching.guidance.radarDistanceMeters)
        assertNull(approaching.guidance.radarType)
        assertNull(approaching.guidance.radarSpeedLimitKmh)
        assertTrue(approaching.guidance.nearbyCameras.isEmpty())
        assertFalse(approaching.guidance.dangerZoneActive)
        assertEquals(200.0, approaching.guidance.dangerZoneDistanceMeters!!, 5.0)
        assertEquals(
            "Zona de peligro a 200 metros.",
            approaching.announcements.single { it.phase == VoicePhase.DANGER_ZONE }.text,
        )

        val inside = fix(250.0)
        assertTrue(inside.guidance.dangerZoneActive)
        assertNull(inside.guidance.dangerZoneDistanceMeters)
        assertNull(inside.guidance.radarDistanceMeters)
        assertEquals(
            "Entras en una zona de peligro.",
            inside.announcements.single { it.phase == VoicePhase.DANGER_ZONE }.text,
        )

        val outside = fix(1300.0)
        assertFalse(outside.guidance.dangerZoneActive)
        assertEquals(
            "Sales de la zona de peligro.",
            outside.announcements.single { it.phase == VoicePhase.DANGER_ZONE }.text,
        )
    }

    @Test
    fun reportsCurrentStreetFromMatchedWay() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(120.0)), 50, 50, name = "Calle Mayor")),
            ),
        )
        val update = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 10f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )
        assertEquals("Calle Mayor", update.guidance.currentStreet)
    }

    @Test
    fun reportsNextHighwayExitAheadWithinCorridor() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(1500.0)), 100, 100)),
                junctions = listOf(
                    OsmJunction(
                        id = 1L,
                        latitude = north(300.0).latitude,
                        longitude = origin.longitude,
                        ref = "12",
                        name = "Salida Norte",
                    ),
                    // Detrás: no cuenta.
                    OsmJunction(
                        id = 2L,
                        latitude = north(-200.0).latitude,
                        longitude = origin.longitude,
                        ref = "10",
                        name = "Salida Sur",
                    ),
                    // Lejos: más de 2500 m.
                    OsmJunction(
                        id = 3L,
                        latitude = north(3000.0).latitude,
                        longitude = origin.longitude,
                        ref = "15",
                        name = "Salida Lejana",
                    ),
                    // Fuera del corredor lateral.
                    OsmJunction(
                        id = 4L,
                        latitude = north(150.0).latitude,
                        longitude = east(300.0).longitude,
                        ref = "11",
                        name = "Salida Lateral",
                    ),
                ),
            ),
        )
        val northbound = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 25f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )
        assertEquals("12", northbound.guidance.nextExitRef)
        assertEquals("Salida Norte", northbound.guidance.nextExitName)
        assertEquals(300.0, northbound.guidance.nextExitDistanceMeters!!, 5.0)
    }

    @Test
    fun doesNotReportExitWithoutHeading() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(1000.0)), 100, 100)),
                junctions = listOf(
                    OsmJunction(
                        id = 1L,
                        latitude = north(300.0).latitude,
                        longitude = origin.longitude,
                        ref = "12",
                        name = null,
                    ),
                ),
            ),
        )
        val stopped = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 0f,
            bearingDegrees = null,
            radarAlertsAllowed = true,
            announceSpeedLimit = false,
        )
        assertNull(stopped.guidance.nextExitRef)
        assertNull(stopped.guidance.nextExitDistanceMeters)
    }

    @Test
    fun resetClearsLoadedData() {
        val session = CruiseSession(templates)
        session.updateData(
            OsmRoadResponse(
                ways = listOf(way(1L, listOf(north(0.0), north(120.0)), 50, 50)),
            ),
        )
        assertTrue(session.hasData)

        session.reset()

        assertFalse(session.hasData)
        val update = session.update(
            latitude = origin.latitude,
            longitude = origin.longitude,
            speedMetersPerSecond = 10f,
            bearingDegrees = 0f,
            radarAlertsAllowed = true,
            announceSpeedLimit = true,
        )
        assertNull(update.guidance.speedLimitKmh)
        assertFalse(update.guidance.hasData)
        assertTrue(update.announcements.isEmpty())
    }
}
