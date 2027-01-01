package com.nvgps.app.offline

import android.util.Log
import btools.router.FormatJson
import btools.router.OsmNodeNamed
import btools.router.RoutingContext
import btools.router.RoutingEngine
import com.nvgps.app.navigation.LatLng
import com.nvgps.app.navigation.RouteOptions
import com.nvgps.app.navigation.RouteResponse
import com.nvgps.app.navigation.RouteResult
import com.nvgps.app.navigation.RouteStep
import com.nvgps.app.navigation.RouteVariant
import com.nvgps.app.navigation.RouteVariantKind
import com.nvgps.app.navigation.VehicleProfile
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Error del motor de rutas sin conexión (sin mensaje: la app usa su texto genérico). */
class OfflineRouteException : Exception()

/**
 * Motor de rutas sin conexión basado en BRouter.
 *
 * Los perfiles de conducción (`.brf` y `lookups.dat`) van dentro de la app.
 * Los segmentos `.rd5` se descargan con cada zona, en bloques de 5x5 grados.
 * El resultado de BRouter se adapta a [RouteResult] para el resto de la app.
 */
object OfflineRouting {
    private const val TAG = "NvGpsRouting"
    private const val SEGMENT_URL_BASE = "https://brouter.de/brouter/segments4/"
    private const val ROUTE_TIMEOUT_MS = 30_000L
    private const val EXTRA_ROUTE_BUDGET_MS = 2_000L
    private const val MIN_EXTRA_ROUTE_MS = 200L
    private const val MAX_EXTRA_ROUTE_METERS = 80_000.0
    private const val TILE_DEGREES = 5.0

    /** Nombres de los segmentos BRouter que cubren el recuadro de la zona. */
    fun segmentNames(area: OfflineArea): List<String> {
        val bounds = OfflinePlanner.boundsFor(area) ?: return emptyList()
        val west = floorIndex(bounds.west)
        val east = floorIndex(bounds.east)
        val south = floorIndex(bounds.south)
        val north = floorIndex(bounds.north)
        if (east < west || north < south) return emptyList()
        val names = ArrayList<String>()
        for (lonIndex in west..east) {
            for (latIndex in south..north) {
                names.add(segmentName(lonIndex * 5, latIndex * 5))
            }
        }
        return names
    }

    fun segmentUrl(name: String): String = SEGMENT_URL_BASE + name

    /** Archivo de perfil BRouter (en assets/brouter) para cada perfil de la app. */
    internal fun profileFor(
        profile: VehicleProfile,
        kind: RouteVariantKind? = null,
    ): String? = when {
        profile == VehicleProfile.TRANSIT -> null
        kind == RouteVariantKind.ECONOMICAL && profile.motorized -> "car-eco.brf"
        profile == VehicleProfile.CAR || profile == VehicleProfile.MOTORCYCLE -> "car-fast.brf"
        profile == VehicleProfile.BICYCLE -> "trekking.brf"
        profile == VehicleProfile.PEDESTRIAN -> "shortest.brf"
        else -> "hiking-mountain.brf"
    }

    /**
     * Calcula la ruta principal y, si hay alternativas, varias rutas sin conexión.
     * Devuelve null si el perfil no admite ruteo sin conexión o la zona no cubre
     * el inicio y el destino. Lanza [OfflineRouteException] si BRouter no
     * encuentra la ruta principal.
     */
    fun routeResponse(
        fromLatitude: Double,
        fromLongitude: Double,
        toLatitude: Double,
        toLongitude: Double,
        options: RouteOptions,
        store: OfflineStore,
        zones: List<OfflineZone>,
        preferred: RouteVariantKind? = null,
    ): RouteResponse? {
        val baseProfile = profileFor(options.profile) ?: return null
        if (!store.hasRoutingDataForPoints(
                zones,
                fromLatitude,
                fromLongitude,
                toLatitude,
                toLongitude,
            )
        ) {
            return null
        }
        if (!fromLatitude.isFinite() || !fromLongitude.isFinite() ||
            !toLatitude.isFinite() || !toLongitude.isFinite()
        ) {
            throw OfflineRouteException()
        }
        val params = profileParams(options)
        val motorized = options.profile.motorized
        // La ruta escénica no tiene perfil sin conexión: se usa la más rápida.
        val wanted = preferredVariantFor(options, preferred)
        if (wanted == RouteVariantKind.ECONOMICAL && motorized) {
            val route = runRoute(
                fromLatitude, fromLongitude, toLatitude, toLongitude,
                store, "car-eco.brf", params + mapOf("avoid_toll" to "1"), 0,
            )
            return RouteResponse(route = route, variants = listOf(RouteVariant(wanted, route)))
        }
        val baseRoutes = ArrayList<RouteResult>()
        baseRoutes.add(
            runRoute(
                fromLatitude, fromLongitude, toLatitude, toLongitude,
                store, baseProfile, params, 0,
            ),
        )
        val wantExtras = allowsOfflineVariants(baseRoutes.first().distanceMeters) && (
            (wanted == null && options.alternates > 0) ||
                wanted == RouteVariantKind.ALTERNATIVE
            )
        var ecoRoute: RouteResult? = null
        if (wantExtras) {
            val deadlineNanos = System.nanoTime() + EXTRA_ROUTE_BUDGET_MS * 1_000_000L
            fun runExtra(
                profileName: String,
                runParams: Map<String, String>,
                alternativeIndex: Int,
            ): RouteResult? {
                val remainingMs = (deadlineNanos - System.nanoTime()) / 1_000_000L
                if (remainingMs < MIN_EXTRA_ROUTE_MS) return null
                return runCatching {
                    runRoute(
                        fromLatitude, fromLongitude, toLatitude, toLongitude,
                        store, profileName, runParams, alternativeIndex, remainingMs,
                    )
                }.getOrNull()
            }
            val maxAlternatives = if (wanted == RouteVariantKind.ALTERNATIVE) {
                2
            } else {
                min(2, options.alternates)
            }
            runExtra(baseProfile, params, 1)?.let { baseRoutes.add(it) }
            if (motorized) {
                ecoRoute = runExtra("car-eco.brf", params + mapOf("avoid_toll" to "1"), 0)
            }
            if (maxAlternatives >= 2) {
                runExtra(baseProfile, params, 2)?.let { baseRoutes.add(it) }
            }
        }
        val variants = selectOfflineVariants(baseRoutes, ecoRoute)
        if (wanted != null) {
            val desiredKind = if (wanted == RouteVariantKind.SHORTEST || wanted == RouteVariantKind.SCENIC) {
                RouteVariantKind.FASTEST
            } else {
                wanted
            }
            val chosen = variants.firstOrNull { it.kind == desiredKind } ?: variants.first()
            return RouteResponse(
                route = chosen.route,
                variants = listOf(RouteVariant(desiredKind, chosen.route)),
            )
        }
        val primary = variants.firstOrNull { it.kind == RouteVariantKind.FASTEST }?.route
            ?: variants.first().route
        return RouteResponse(route = primary, variants = variants)
    }

    /** Variante sin conexión que corresponde a las opciones de cálculo activas. */
    internal fun preferredVariantFor(
        options: RouteOptions,
        preferred: RouteVariantKind?,
    ): RouteVariantKind? = when {
        preferred != null -> preferred
        options.economical && options.profile.motorized -> RouteVariantKind.ECONOMICAL
        else -> null
    }

    private fun runRoute(
        fromLatitude: Double,
        fromLongitude: Double,
        toLatitude: Double,
        toLongitude: Double,
        store: OfflineStore,
        profileName: String,
        params: Map<String, String>,
        alternativeIndex: Int,
        timeoutMs: Long = ROUTE_TIMEOUT_MS,
    ): RouteResult {
        val profileFile = store.prepareRoutingProfile(profileName) ?: throw OfflineRouteException()
        val waypoints = listOf(
            waypoint("from", fromLatitude, fromLongitude),
            waypoint("to", toLatitude, toLongitude),
        )
        val context = RoutingContext().apply {
            localFunction = profileFile.absolutePath
            turnInstructionMode = 1
            keyValues = params
            alternativeIdx = alternativeIndex
        }
        val engine = RoutingEngine(
            null,
            null,
            store.routingSegmentsDir(),
            waypoints,
            context,
            RoutingEngine.BROUTER_ENGINEMODE_ROUTING,
        )
        engine.quite = true
        val startedAt = System.currentTimeMillis()
        engine.doRun(timeoutMs)
        val track = engine.foundTrack
        val error = engine.errorMessage
        if (!error.isNullOrBlank() || track == null || track.nodes.isEmpty()) {
            Log.w(TAG, "BRouter no encontró ruta (${System.currentTimeMillis() - startedAt} ms): $error")
            throw OfflineRouteException()
        }
        val json = runCatching { FormatJson(context).format(track) }.getOrNull()
            ?: throw OfflineRouteException()
        return parseTrackJson(json) ?: throw OfflineRouteException()
    }

    /** Convierte el JSON de BRouter (FormatJson) en el modelo de ruta de la app. */
    internal fun parseTrackJson(json: String): RouteResult? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val feature = root.optJSONArray("features")?.optJSONObject(0) ?: return null
        val props = feature.optJSONObject("properties") ?: return null
        val coordinates = feature.optJSONObject("geometry")?.optJSONArray("coordinates")
            ?: return null
        val geometry = ArrayList<LatLng>(coordinates.length())
        for (index in 0 until coordinates.length()) {
            val point = coordinates.optJSONArray(index) ?: continue
            val longitude = point.optDouble(0, Double.NaN)
            val latitude = point.optDouble(1, Double.NaN)
            if (latitude.isFinite() && longitude.isFinite()) {
                geometry.add(LatLng(latitude, longitude))
            }
        }
        if (geometry.size < 2) return null
        val distances = DoubleArray(geometry.size)
        for (index in 1 until geometry.size) {
            distances[index] = distances[index - 1] +
                haversineMeters(geometry[index - 1], geometry[index])
        }
        val totalDistance = distances.last()
        if (!(totalDistance > 0.0)) return null
        val totalTime = props.optString("total-time").toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val times = readTimes(props.optJSONArray("times"), geometry.size)
        val hints = readHints(props.optJSONArray("voicehints"), geometry.lastIndex)

        val steps = ArrayList<RouteStep>(hints.size + 2)
        val firstStart = hints.firstOrNull()?.let { distances[it.index] } ?: totalDistance
        val startTime = times?.get(0) ?: 0.0
        val firstHintsIndex = hints.firstOrNull()?.index ?: geometry.lastIndex
        val firstEndTime = times?.get(firstHintsIndex) ?: (totalTime * firstStart / totalDistance)
        steps.add(
            RouteStep(
                type = 1,
                instruction = "Sigue la ruta.",
                streetName = null,
                startDistanceMeters = 0.0,
                endDistanceMeters = firstStart,
                lengthMeters = firstStart,
                timeSeconds = (firstEndTime - startTime).coerceAtLeast(0.0),
            ),
        )
        for ((position, hint) in hints.withIndex()) {
            val startIndex = hint.index
            val nextHint = hints.getOrNull(position + 1)
            val endIndex = nextHint?.index ?: geometry.lastIndex
            val startDistance = distances[startIndex]
            val endDistance = if (endIndex > startIndex) distances[endIndex] else startDistance
            val length = (endDistance - startDistance).coerceAtLeast(0.0)
            val fromTime = times?.get(startIndex)
            val toTime = if (endIndex > startIndex) times?.get(endIndex) else fromTime
            val time = if (fromTime != null && toTime != null && toTime >= fromTime) {
                toTime - fromTime
            } else if (totalTime > 0.0) {
                totalTime * length / totalDistance
            } else {
                0.0
            }
            steps.add(
                RouteStep(
                    type = maneuverTypeFor(hint.command),
                    instruction = instructionFor(hint.command, hint.exit),
                    streetName = null,
                    startDistanceMeters = startDistance,
                    endDistanceMeters = endDistance,
                    lengthMeters = length,
                    timeSeconds = time,
                ),
            )
        }
        steps.add(
            RouteStep(
                type = 4,
                instruction = "Llegada a tu destino.",
                streetName = null,
                startDistanceMeters = totalDistance,
                endDistanceMeters = totalDistance,
                lengthMeters = 0.0,
                timeSeconds = 0.0,
            ),
        )
        return RouteResult(
            geometry = geometry,
            steps = steps,
            distanceMeters = totalDistance,
            durationSeconds = totalTime,
        )
    }

    /** Las rutas largas no calculan variantes extra para no demorar la pantalla de ruta. */
    internal fun allowsOfflineVariants(distanceMeters: Double): Boolean =
        distanceMeters <= MAX_EXTRA_ROUTE_METERS

    /** Indica si alguna zona con datos de ruteo cubre el inicio y el destino. */
    internal fun routingAvailableFor(
        zones: List<OfflineZone>,
        hasData: (OfflineZone) -> Boolean,
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double,
    ): Boolean = zones.any { zone ->
        hasData(zone) &&
            zone.contains(startLatitude, startLongitude) &&
            zone.contains(endLatitude, endLongitude)
    }

    /** Elige variantes útiles entre las rutas calculadas sin conexión. */
    internal fun selectOfflineVariants(
        baseRoutes: List<RouteResult>,
        ecoRoute: RouteResult? = null,
    ): List<RouteVariant> {
        val candidates = ArrayList<RouteResult>()
        fun add(route: RouteResult) {
            if (candidates.none { sameGeometry(it, route) }) candidates.add(route)
        }
        baseRoutes.forEach(::add)
        if (ecoRoute != null) add(ecoRoute)
        val fastest = candidates.minByOrNull { it.durationSeconds } ?: return emptyList()
        val result = ArrayList<RouteVariant>()
        result.add(RouteVariant(RouteVariantKind.FASTEST, fastest))
        if (ecoRoute != null && result.none { sameGeometry(it.route, ecoRoute) }) {
            result.add(RouteVariant(RouteVariantKind.ECONOMICAL, ecoRoute))
        }
        for (candidate in candidates) {
            if (result.size >= 4) break
            if (result.none { sameGeometry(it.route, candidate) }) {
                result.add(RouteVariant(RouteVariantKind.ALTERNATIVE, candidate))
            }
        }
        return result
    }

    private fun sameGeometry(a: RouteResult, b: RouteResult): Boolean =
        a.geometry == b.geometry

    /** Tipo de maniobra de Valhalla equivalente a un comando JSON de BRouter (1..18). */
    internal fun maneuverTypeFor(command: Int): Int = when (command) {
        2 -> 15
        3 -> 16
        4 -> 14
        5 -> 10
        6 -> 9
        7 -> 11
        8 -> 24
        9 -> 23
        10, 15 -> 13
        11 -> 12
        13, 14 -> 26
        17 -> 21
        18 -> 20
        else -> 8
    }

    /** Texto de la maniobra en español a partir del comando JSON de BRouter. */
    internal fun instructionFor(command: Int, exit: Int): String = when (command) {
        2 -> "Gira a la izquierda"
        3 -> "Gira levemente a la izquierda"
        4 -> "Gira cerrado a la izquierda"
        5 -> "Gira a la derecha"
        6 -> "Gira levemente a la derecha"
        7 -> "Gira cerrado a la derecha"
        8 -> "Mantente a la izquierda"
        9 -> "Mantente a la derecha"
        10 -> "Haz un cambio de sentido a la izquierda"
        11 -> "Haz un cambio de sentido a la derecha"
        13, 14 -> if (exit != 0) {
            "Entra en la rotonda y toma la salida ${abs(exit)}"
        } else {
            "Entra en la rotonda"
        }
        15 -> "Haz un cambio de sentido"
        17 -> "Toma la salida a la izquierda"
        18 -> "Toma la salida a la derecha"
        else -> "Sigue recto"
    }

    private data class Hint(val index: Int, val command: Int, val exit: Int)

    private fun readHints(array: JSONArray?, lastIndex: Int): List<Hint> {
        if (array == null) return emptyList()
        val hints = ArrayList<Hint>(array.length())
        var previous = -1
        for (position in 0 until array.length()) {
            val row = array.optJSONArray(position) ?: continue
            val index = row.optInt(0, -1)
            if (index !in 0..lastIndex || index <= previous) continue
            hints.add(
                Hint(
                    index = index,
                    command = row.optInt(1, 1),
                    exit = row.optInt(2, 0),
                ),
            )
            previous = index
        }
        return hints
    }

    private fun readTimes(array: JSONArray?, expected: Int): DoubleArray? {
        if (array == null || array.length() != expected) return null
        return DoubleArray(expected) { index -> array.optDouble(index, 0.0) }
    }

    private fun profileParams(options: RouteOptions): Map<String, String> {
        if (!options.profile.motorized) return emptyMap()
        val params = HashMap<String, String>()
        if (options.avoidTolls) params["avoid_toll"] = "1"
        if (options.avoidHighways) params["avoid_motorways"] = "1"
        if (options.avoidUnpaved) params["avoid_unpaved"] = "1"
        if (options.avoidFerries) params["avoid_ferries"] = "1"
        if (options.avoidTunnels) params["avoid_tunnels"] = "1"
        return params
    }

    private fun waypoint(name: String, latitude: Double, longitude: Double): OsmNodeNamed =
        OsmNodeNamed().apply {
            this.name = name
            ilon = (longitudeToInt(longitude))
            ilat = (latitudeToInt(latitude))
        }

    private fun longitudeToInt(longitude: Double): Int =
        ((longitude + 180.0) * 1_000_000.0 + 0.5).toInt()

    private fun latitudeToInt(latitude: Double): Int =
        ((latitude + 90.0) * 1_000_000.0 + 0.5).toInt()

    private fun segmentName(longitude: Int, latitude: Int): String {
        val ew = if (longitude >= 0) "E" else "W"
        val ns = if (latitude >= 0) "N" else "S"
        return "$ew${abs(longitude)}_$ns${abs(latitude)}.rd5"
    }

    /** Índice del bloque de 5 grados, con un margen para no añadir el bloque vecino. */
    private fun floorIndex(degrees: Double): Int =
        floor((degrees - 1e-7) / TILE_DEGREES).toInt()

    private fun haversineMeters(a: LatLng, b: LatLng): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val deltaLat = lat2 - lat1
        val deltaLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(lat1) * cos(lat2) * sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2.0 * 6_371_008.8 * asin(min(1.0, sqrt(h)))
    }
}
