package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProfileTest {
    @Test
    fun fromKeyMapsKnownProfilesAndDefaultsToCar() {
        assertEquals(VehicleProfile.CAR, VehicleProfile.fromKey("car"))
        assertEquals(VehicleProfile.MOTORCYCLE, VehicleProfile.fromKey("motorcycle"))
        assertEquals(VehicleProfile.BICYCLE, VehicleProfile.fromKey("bicycle"))
        assertEquals(VehicleProfile.PEDESTRIAN, VehicleProfile.fromKey("pedestrian"))
        assertEquals(VehicleProfile.CAR, VehicleProfile.fromKey(null))
        assertEquals(VehicleProfile.CAR, VehicleProfile.fromKey("unknown"))
    }

    @Test
    fun profilesUseExpectedValhallaCostingAndMotorizedFlag() {
        assertEquals("auto", VehicleProfile.CAR.costing)
        assertEquals("motorcycle", VehicleProfile.MOTORCYCLE.costing)
        assertEquals("bicycle", VehicleProfile.BICYCLE.costing)
        assertEquals("pedestrian", VehicleProfile.PEDESTRIAN.costing)
        assertTrue(VehicleProfile.CAR.motorized)
        assertTrue(VehicleProfile.MOTORCYCLE.motorized)
        assertFalse(VehicleProfile.BICYCLE.motorized)
        assertFalse(VehicleProfile.PEDESTRIAN.motorized)
    }

    @Test
    fun forVehicleProfileRemovesVehicleWarningsFromNonMotorizedRoutes() {
        val step = RouteStep(
            type = 1,
            instruction = "Gira a la derecha",
            streetName = "Calle",
            startDistanceMeters = 0.0,
            endDistanceMeters = 100.0,
            lengthMeters = 100.0,
            timeSeconds = 20.0,
            speedLimitKmh = 50,
            laneHint = "Derecha",
            laneGuide = LaneGuide(
                lanes = listOf(LaneInfo(listOf(LaneDirection.RIGHT))),
                recommendedIndex = 0,
            ),
            signpost = "Centro",
        )
        val route = RouteResult(
            geometry = listOf(LatLng(19.0, -99.0), LatLng(19.001, -99.0)),
            steps = listOf(step),
            distanceMeters = 100.0,
            durationSeconds = 20.0,
            speedCameras = listOf(SpeedCamera(1, 19.0, -99.0, speedLimitKmh = 50)),
            trafficSignals = listOf(TrafficSignal(2, 19.0, -99.0)),
        )

        val carRoute = route.forVehicleProfile(VehicleProfile.CAR)
        assertEquals(1, carRoute.speedCameras.size)
        assertEquals(50, carRoute.steps.first().speedLimitKmh)
        assertEquals("Derecha", carRoute.steps.first().laneHint)
        assertEquals(0, carRoute.steps.first().laneGuide?.recommendedIndex)

        val bicycleRoute = route.forVehicleProfile(VehicleProfile.BICYCLE)
        assertTrue(bicycleRoute.speedCameras.isEmpty())
        assertTrue(bicycleRoute.trafficSignals.isEmpty())
        assertEquals(null, bicycleRoute.steps.first().speedLimitKmh)
        assertEquals(null, bicycleRoute.steps.first().laneHint)
        assertEquals(null, bicycleRoute.steps.first().laneGuide)
        assertEquals(null, bicycleRoute.steps.first().signpost)
        assertEquals(route.distanceMeters, bicycleRoute.distanceMeters, 0.0)
        assertEquals(route.durationSeconds, bicycleRoute.durationSeconds, 0.0)
    }
}
