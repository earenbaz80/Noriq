package com.nvgps.app.navigation

data class LatLng(
    val latitude: Double,
    val longitude: Double,
)

data class PlaceResult(
    val name: String,
    val displayName: String,
    val latitude: Double,
    val longitude: Double,
)

/** Radar de velocidad de OpenStreetMap (`highway=speed_camera`). */
data class SpeedCamera(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val name: String? = null,
    val speedLimitKmh: Int? = null,
    val routeProgressMeters: Double = 0.0,
)

/** Semáforo de OpenStreetMap (`highway=traffic_signals`). */
data class TrafficSignal(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
)

data class RouteStep(
    val type: Int,
    val instruction: String,
    val streetName: String?,
    val startDistanceMeters: Double,
    val endDistanceMeters: Double,
    val lengthMeters: Double,
    val timeSeconds: Double,
    val verbalAlert: String? = null,
    val verbalPre: String? = null,
    val verbalSuccinct: String? = null,
    val verbalPost: String? = null,
    val speedLimitKmh: Int? = null,
    val laneHint: String? = null,
    val signpost: String? = null,
)

data class RouteResult(
    val geometry: List<LatLng>,
    val steps: List<RouteStep>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val isImported: Boolean = false,
    val speedCameras: List<SpeedCamera> = emptyList(),
    val trafficSignals: List<TrafficSignal> = emptyList(),
)

/** Perfil de vehículo: define el costing de Valhalla y si aplican avisos de vehículo. */
enum class VehicleProfile(
    val key: String,
    val costing: String,
    val motorized: Boolean,
) {
    CAR("car", "auto", true),
    MOTORCYCLE("motorcycle", "motorcycle", true),
    BICYCLE("bicycle", "bicycle", false),
    PEDESTRIAN("pedestrian", "pedestrian", false),
    ;

    companion object {
        fun fromKey(key: String?): VehicleProfile =
            entries.firstOrNull { it.key == key } ?: CAR
    }
}

/** En bicicleta o a pie no aplican radares, avisos de carril ni límites de velocidad. */
fun RouteResult.forVehicleProfile(profile: VehicleProfile): RouteResult {
    if (profile.motorized) return this
    return copy(
        steps = steps.map { step ->
            step.copy(speedLimitKmh = null, laneHint = null, signpost = null)
        },
        speedCameras = emptyList(),
        trafficSignals = emptyList(),
    )
}
