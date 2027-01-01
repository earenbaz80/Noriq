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

/** Tipo de cámara cuando las etiquetas de OpenStreetMap lo indican. */
enum class SpeedCameraType(val key: String) {
    FIXED("fixed"),
    MOBILE("mobile"),
    RED_LIGHT("red_light"),
    AVERAGE_SPEED("average_speed"),
    /** Controla la velocidad y también el semáforo en rojo. */
    FIXED_RED_LIGHT("fixed_red_light"),
    /** Controla restricciones de tráfico: carril bus, zona restringida o invasión de carril. */
    RESTRICTED("restricted"),
    ;

    companion object {
        fun fromKey(key: String?): SpeedCameraType? {
            val clean = key?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.key == clean }
        }
    }
}

/** Radio de la zona de peligro que sustituye al punto exacto de la cámara. */
const val DANGER_ZONE_RADIUS_METERS = 500.0

/** Cómo se avisa de las cámaras según la normativa del país. */
enum class RadarAlertMode {
    /** Ubicación exacta, tipo y límite de la cámara. */
    FULL,
    /** Zona aproximada: sin punto exacto, tipo ni límite de la cámara. */
    ZONE,
    /** Sin avisos. */
    OFF,
}

/** Cámara de control de OpenStreetMap (`highway=speed_camera` u otra etiqueta de control). */
data class SpeedCamera(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val name: String? = null,
    val speedLimitKmh: Int? = null,
    val routeProgressMeters: Double = 0.0,
    val type: SpeedCameraType? = null,
)

/**
 * Tramo de velocidad media de OpenStreetMap (`type=enforcement` con
 * `enforcement=average_speed`, o vía con `enforcement=average_speed`).
 * [path] va de la entrada a la salida cuando [directional] es true.
 * [routeStartMeters] y [routeEndMeters] solo se rellenan al aplicarlo a una ruta.
 */
data class AverageSpeedZone(
    val id: String,
    val path: List<LatLng>,
    val speedLimitKmh: Int? = null,
    val directional: Boolean = false,
    val routeStartMeters: Double? = null,
    val routeEndMeters: Double? = null,
)

/** Señal de límite de velocidad de OpenStreetMap dentro de la ruta. */
data class SpeedLimitSign(
    val routeProgressMeters: Double,
    val speedLimitKmh: Int,
)

/** Semáforo de OpenStreetMap (`highway=traffic_signals`). */
data class TrafficSignal(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
)

/** Flecha de un carril según los valores de `turn:lanes` de OpenStreetMap. */
enum class LaneDirection {
    LEFT,
    SLIGHT_LEFT,
    SHARP_LEFT,
    THROUGH,
    SLIGHT_RIGHT,
    SHARP_RIGHT,
    RIGHT,
    UTURN,
    MERGE_LEFT,
    MERGE_RIGHT,
}

/** Un carril de la vía de aproximación y las maniobras que permite. */
data class LaneInfo(
    val arrows: List<LaneDirection>,
)

/** Carriles visuales de una maniobra y el carril recomendado para tomarla. */
data class LaneGuide(
    val lanes: List<LaneInfo>,
    val recommendedIndex: Int? = null,
) {
    init {
        require(lanes.isNotEmpty()) { "LaneGuide necesita al menos un carril" }
        require(recommendedIndex == null || recommendedIndex in lanes.indices) {
            "recommendedIndex fuera de los carriles"
        }
    }
}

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
    val laneGuide: LaneGuide? = null,
    val signpost: String? = null,
)

data class RouteResult(
    val geometry: List<LatLng>,
    val steps: List<RouteStep>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val isImported: Boolean = false,
    val speedCameras: List<SpeedCamera> = emptyList(),
    val speedLimitSigns: List<SpeedLimitSign> = emptyList(),
    val trafficSignals: List<TrafficSignal> = emptyList(),
    val averageSpeedZones: List<AverageSpeedZone> = emptyList(),
    val hasToll: Boolean = false,
    val hasHighway: Boolean = false,
    val hasFerry: Boolean = false,
)

/** Tipo de variante de ruta que se ofrece antes de iniciar la navegación. */
enum class RouteVariantKind {
    FASTEST,
    SHORTEST,
    ECONOMICAL,
    SCENIC,
    ALTERNATIVE,
}

/** Una ruta alternativa que se puede elegir antes de iniciar la navegación. */
data class RouteVariant(
    val kind: RouteVariantKind,
    val route: RouteResult,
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
    HIKING("hiking", "pedestrian", false),
    TRANSIT("transit", "multimodal", false),
    ;

    companion object {
        fun fromKey(key: String?): VehicleProfile =
            entries.firstOrNull { it.key == key } ?: CAR
    }
}

/** Indica si la ruta ya tiene algún límite de velocidad aplicado (OSM local o en línea). */
fun RouteResult.hasSpeedLimits(): Boolean =
    speedLimitSigns.any { it.speedLimitKmh > 0 } ||
        steps.any { step -> step.speedLimitKmh?.let { it > 0 } == true }

/** En bicicleta o a pie no aplican radares, avisos de carril ni límites de velocidad. */
fun RouteResult.forVehicleProfile(profile: VehicleProfile): RouteResult {
    if (profile.motorized) return this
    return copy(
        steps = steps.map { step ->
            step.copy(speedLimitKmh = null, laneHint = null, laneGuide = null, signpost = null)
        },
        speedCameras = emptyList(),
        speedLimitSigns = emptyList(),
        trafficSignals = emptyList(),
        averageSpeedZones = emptyList(),
    )
}
