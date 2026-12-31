package com.nvgps.app.navigation

/** Tipo de evento de la barra de ruta. */
enum class RouteBarEventKind {
    CAMERA,
    AVERAGE_SPEED_ZONE,
    DANGER_ZONE,
}

/** Próximo aviso de la ruta que se muestra en la barra de ruta. */
data class RouteBarEvent(
    val kind: RouteBarEventKind,
    val distanceMeters: Double,
    val cameraType: SpeedCameraType? = null,
    val speedLimitKmh: Int? = null,
    val active: Boolean = false,
)

/** Número máximo de avisos que muestra la barra de ruta. */
const val MAX_ROUTE_BAR_EVENTS = 3

/**
 * Próximos avisos de la ruta ordenados por distancia.
 *
 * [progressMeters] es la distancia recorrida desde el inicio de la ruta.
 * En modo ZONE solo devuelve zonas de peligro, sin tipo ni límite de cámara.
 * En modo OFF no devuelve nada.
 */
fun buildRouteBarEvents(
    route: RouteResult,
    progressMeters: Double,
    radarMode: RadarAlertMode,
    averageZoneWarnings: Boolean = true,
    maxEvents: Int = MAX_ROUTE_BAR_EVENTS,
): List<RouteBarEvent> {
    if (maxEvents <= 0) return emptyList()
    val progress = progressMeters.coerceAtLeast(0.0)
    val events = mutableListOf<RouteBarEvent>()
    when (radarMode) {
        RadarAlertMode.OFF -> Unit
        RadarAlertMode.ZONE -> {
            route.speedCameras
                .filter { it.routeProgressMeters >= progress - 1.0 }
                .forEach { camera ->
                    val zoneStart = (camera.routeProgressMeters - DANGER_ZONE_RADIUS_METERS)
                        .coerceAtLeast(progress)
                    events += RouteBarEvent(
                        kind = RouteBarEventKind.DANGER_ZONE,
                        distanceMeters = (zoneStart - progress).coerceAtLeast(0.0),
                    )
                }
        }
        RadarAlertMode.FULL -> {
            route.speedCameras
                .filter { it.routeProgressMeters >= progress - 1.0 }
                .forEach { camera ->
                    events += RouteBarEvent(
                        kind = RouteBarEventKind.CAMERA,
                        distanceMeters = (camera.routeProgressMeters - progress).coerceAtLeast(0.0),
                        cameraType = camera.type,
                        speedLimitKmh = camera.speedLimitKmh,
                    )
                }
            if (averageZoneWarnings) {
                route.averageSpeedZones.forEach { zone ->
                    val start = zone.routeStartMeters ?: return@forEach
                    val end = zone.routeEndMeters ?: return@forEach
                    if (end < progress) return@forEach
                    val active = start <= progress
                    events += RouteBarEvent(
                        kind = RouteBarEventKind.AVERAGE_SPEED_ZONE,
                        distanceMeters = if (active) 0.0 else (start - progress).coerceAtLeast(0.0),
                        speedLimitKmh = zone.speedLimitKmh,
                        active = active,
                    )
                }
            }
        }
    }
    return events.sortedBy { it.distanceMeters }.take(maxEvents)
}
