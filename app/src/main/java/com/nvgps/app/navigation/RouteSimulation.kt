package com.nvgps.app.navigation

/** Posición simulada sobre la geometría de una ruta. */
data class SimulatedRoutePoint(
    val latitude: Double,
    val longitude: Double,
    val bearingDegrees: Float,
)

/**
 * Devuelve el punto de la geometría que está a [distanceMeters] del inicio.
 * La distancia se limita al recorrido total de la ruta.
 */
fun routePointAtDistance(geometry: List<LatLng>, distanceMeters: Double): SimulatedRoutePoint? {
    if (geometry.size < 2) return null
    var total = 0.0
    for (i in 0 until geometry.size - 1) {
        total += haversineMeters(geometry[i], geometry[i + 1])
    }
    if (total <= 0.0) return null
    var remaining = distanceMeters.coerceIn(0.0, total)
    for (i in 0 until geometry.size - 1) {
        val a = geometry[i]
        val b = geometry[i + 1]
        val segment = haversineMeters(a, b)
        if (segment <= 0.0) continue
        if (remaining <= segment || i == geometry.size - 2) {
            val fraction = (remaining / segment).coerceIn(0.0, 1.0)
            return SimulatedRoutePoint(
                latitude = a.latitude + (b.latitude - a.latitude) * fraction,
                longitude = a.longitude + (b.longitude - a.longitude) * fraction,
                bearingDegrees = bearingDegrees(a, b).toFloat(),
            )
        }
        remaining -= segment
    }
    return null
}

/** Recorrido total de la geometría en metros. */
fun routeDistanceMeters(geometry: List<LatLng>): Double {
    var total = 0.0
    for (i in 0 until geometry.size - 1) {
        total += haversineMeters(geometry[i], geometry[i + 1])
    }
    return total
}
