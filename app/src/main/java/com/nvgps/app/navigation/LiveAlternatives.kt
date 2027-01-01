package com.nvgps.app.navigation

/** Alternativa encontrada durante la navegación con un ahorro de tiempo suficiente. */
data class LiveAlternative(
    val route: RouteResult,
    val variantKind: RouteVariantKind,
    val timeSavedSeconds: Double,
    val distanceDeltaMeters: Double,
)

/** Un porcentaje de distancia extra que se acepta para no proponer un rodeo excesivo. */
private const val MAX_EXTRA_DISTANCE_FRACTION = 0.25

/**
 * Elige la mejor alternativa en directo frente a la ruta activa.
 *
 * Descarta rutas con la misma geometría que la principal y las que empeoran la
 * distancia más de un 25 %. Solo devuelve una alternativa si ahorra al menos
 * [minSavedSeconds] segundos. Nunca lanza.
 */
internal fun bestLiveAlternative(
    primary: RouteResult,
    alternatives: List<RouteResult>,
    minSavedSeconds: Double = 30.0,
): LiveAlternative? {
    if (primary.durationSeconds <= 0.0) return null
    val maxDistance = primary.distanceMeters * (1.0 + MAX_EXTRA_DISTANCE_FRACTION)
    val candidates = alternatives.filter { candidate ->
        candidate.durationSeconds > 0.0 &&
            candidate.geometry != primary.geometry &&
            (primary.distanceMeters <= 0.0 || candidate.distanceMeters <= maxDistance)
    }
    val best = candidates.minByOrNull { it.durationSeconds } ?: return null
    val saved = primary.durationSeconds - best.durationSeconds
    if (saved < minSavedSeconds) return null
    val kind = when {
        best.hasFerry != primary.hasFerry -> RouteVariantKind.ALTERNATIVE
        !best.hasToll && primary.hasToll -> RouteVariantKind.ECONOMICAL
        else -> RouteVariantKind.FASTEST
    }
    return LiveAlternative(
        route = best,
        variantKind = kind,
        timeSavedSeconds = saved,
        distanceDeltaMeters = best.distanceMeters - primary.distanceMeters,
    )
}
