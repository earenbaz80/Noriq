package com.nvgps.app.navigation

import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.pow

/**
 * Servicios públicos gratuitos y autoalojables:
 * - Búsqueda: Nominatim (https://nominatim.openstreetmap.org), uso moderado.
 * - Rutas: Valhalla de FOSSGIS (https://valhalla1.openstreetmap.de), uso razonable.
 * - Datos de vía y radares: Overpass API de OpenStreetMap (ODbL), uso moderado.
 * Cambia estas URL por las de tu instancia propia si la necesitas.
 */
/** Preferencias de cálculo de ruta que admite el servicio Valhalla. */
data class RouteOptions(
    val avoidTolls: Boolean = false,
    val avoidHighways: Boolean = false,
    val avoidFerries: Boolean = false,
    val avoidUnpaved: Boolean = false,
    val avoidTunnels: Boolean = false,
    val shortest: Boolean = false,
    /** Ruta económica: sin peajes, menos autopistas y velocidad más moderada. */
    val economical: Boolean = false,
    /** Ruta escénica: evita autopistas y penaliza peajes. */
    val scenic: Boolean = false,
    val profile: VehicleProfile = VehicleProfile.CAR,
    val alternates: Int = 0,
)

/** Ruta principal, alternativas y variantes ya clasificadas. */
data class RouteResponse(
    val route: RouteResult,
    val alternates: List<RouteResult> = emptyList(),
    val variants: List<RouteVariant> = emptyList(),
)

object NavigationApi {
    private const val TAG = "NvGpsApi"
    private const val NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search"
    private const val NOMINATIM_REVERSE_URL = "https://nominatim.openstreetmap.org/reverse"
    private const val VALHALLA_ROUTE_URL = "https://valhalla1.openstreetmap.de/route"
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000

    private val executor = Executors.newSingleThreadExecutor()
    private val osmExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class FetchedRoute(
        val route: RouteResult,
        val baseRoute: RouteResult? = null,
        val localData: OsmRoadResponse? = null,
        val alternates: List<RouteResult> = emptyList(),
        val variants: List<RouteVariant> = emptyList(),
    )

    fun search(query: String, onResult: (Result<List<PlaceResult>>) -> Unit) {
        executor.execute {
            val result = runCatching { searchPlaces(query) }
            mainHandler.post { onResult(result) }
        }
    }

    fun route(
        fromLatitude: Double,
        fromLongitude: Double,
        toLatitude: Double,
        toLongitude: Double,
        options: RouteOptions = RouteOptions(),
        offlineRoute: (() -> RouteResponse?)? = null,
        offlineOsm: OfflineOsmProvider? = null,
        onOsmLimits: ((RouteResult?, Boolean) -> Unit)? = null,
        onOsmDetails: ((RouteResult) -> Unit)? = null,
        onResult: (Result<RouteResponse>) -> Unit,
    ) {
        executor.execute {
            val fetched = runCatching {
                if (offlineRoute != null) {
                    offlineFetchedRoute(offlineRoute, offlineOsm, options)
                } else {
                    fetchRoute(fromLatitude, fromLongitude, toLatitude, toLongitude, options, offlineOsm)
                }
            }
            mainHandler.post {
                onResult(fetched.map { RouteResponse(it.route, it.alternates, it.variants) })
            }
            val initial = fetched.getOrNull() ?: return@execute
            if (offlineRoute != null) {
                if (options.profile.motorized) {
                    val hasLimits = initial.route.hasSpeedLimits()
                    onOsmLimits?.let { callback ->
                        mainHandler.post { callback(initial.route.takeIf { hasLimits }, hasLimits) }
                    }
                }
                return@execute
            }
            val baseRoute = initial.baseRoute ?: return@execute
            if (onOsmLimits == null && onOsmDetails == null) return@execute
            // Overpass va en otro hilo: no bloquea la ruta ni la cola de búsquedas.
            osmExecutor.execute {
                loadRouteOsm(
                    baseRoute = baseRoute,
                    localData = initial.localData,
                    options = options,
                    onOsmLimits = onOsmLimits,
                    onOsmDetails = onOsmDetails,
                )
            }
        }
    }

    /**
     * Carga límites, radares y avisos OSM para una ruta ya calculada (por ejemplo,
     * una variante elegida antes de navegar). No vuelve a pedir la ruta a Valhalla.
     */
    fun enrichRoute(
        route: RouteResult,
        options: RouteOptions = RouteOptions(),
        offlineOsm: OfflineOsmProvider? = null,
        onOsmLimits: ((RouteResult?, Boolean) -> Unit)? = null,
        onOsmDetails: ((RouteResult) -> Unit)? = null,
    ) {
        if (!options.profile.motorized) return
        osmExecutor.execute {
            val localData = runCatching { offlineOsm?.load(route) }.getOrNull()
            if (localData != null) {
                val localRoute = runCatching {
                    OsmRoadData.enrichLocal(route, localData).forVehicleProfile(options.profile)
                }.getOrNull()
                if (localRoute != null) {
                    mainHandler.post { onOsmDetails?.invoke(localRoute) }
                }
            }
            loadRouteOsm(
                baseRoute = route,
                localData = localData,
                options = options,
                onOsmLimits = onOsmLimits,
                onOsmDetails = onOsmDetails,
            )
        }
    }

    /** Consulta Overpass y entrega los datos OSM en el hilo principal. */
    private fun loadRouteOsm(
        baseRoute: RouteResult,
        localData: OsmRoadResponse?,
        options: RouteOptions,
        onOsmLimits: ((RouteResult?, Boolean) -> Unit)?,
        onOsmDetails: ((RouteResult) -> Unit)?,
    ) {
        var limitsData: OsmRoadResponse? = null
        val limitsResult = runCatching {
            OsmRoadRepository.loadRouteLimits(baseRoute)
        }.getOrNull()
        if (limitsResult != null && limitsResult.success && limitsResult.response.hasData()) {
            val limitsResponse = limitsResult.response
            limitsData = limitsResponse
            val merged = if (localData != null) {
                OsmRoadData.mergeResponses(limitsResponse, localData)
            } else {
                limitsResponse
            }
            val limitsRoute = runCatching {
                OsmRoadData.apply(baseRoute, merged).forVehicleProfile(options.profile)
            }.getOrNull()
            val available = limitsRoute?.hasSpeedLimits() == true
            onOsmLimits?.let { callback ->
                val update = limitsRoute.takeIf { available }
                mainHandler.post { callback(update, available) }
            }
        } else {
            onOsmLimits?.let { callback ->
                mainHandler.post { callback(null, false) }
            }
        }

        val detailsResult = runCatching {
            OsmRoadRepository.loadRouteDetails(baseRoute)
        }.getOrNull()
        val detailsData = detailsResult?.response?.takeIf {
            detailsResult.success && it.hasData()
        }
        val limitsForMerge = limitsData
        var merged = detailsData
        if (limitsForMerge != null) {
            merged = if (merged != null) {
                OsmRoadData.mergeResponses(limitsForMerge, merged)
            } else {
                limitsForMerge
            }
        }
        if (localData != null) {
            merged = if (merged != null) {
                OsmRoadData.mergeResponses(merged, localData)
            } else {
                localData
            }
        }
        if (onOsmDetails != null && merged != null) {
            val fullRoute = runCatching {
                OsmRoadData.apply(baseRoute, merged).forVehicleProfile(options.profile)
            }.getOrNull()
            if (fullRoute != null) {
                mainHandler.post { onOsmDetails(fullRoute) }
            }
        }
    }

    /** Obtiene las reglas de conducción del país de una coordenada (Nominatim reverse). */
    fun reverseCountry(
        latitude: Double,
        longitude: Double,
        onResult: (CountryRules?) -> Unit,
    ) {
        executor.execute {
            val rules = runCatching { fetchCountryRules(latitude, longitude) }.getOrNull()
            mainHandler.post { onResult(rules) }
        }
    }

    private fun fetchCountryRules(latitude: Double, longitude: Double): CountryRules? {
        val url = URL(
            "$NOMINATIM_REVERSE_URL?format=jsonv2&lat=$latitude&lon=$longitude" +
                "&zoom=3&addressdetails=1&accept-language=es",
        )
        val connection = openConnection(url)
        try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val address = JSONObject(body).optJSONObject("address") ?: return null
            val code = address.optString("country_code").trim().lowercase()
            return CountryRules.forCode(code)
        } finally {
            connection.disconnect()
        }
    }

    private fun searchPlaces(query: String): List<PlaceResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL(
            "$NOMINATIM_SEARCH_URL?format=jsonv2&q=$encoded&limit=6&addressdetails=1&accept-language=es",
        )
        val connection = openConnection(url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException(
                    if (code == 429) "El buscador está ocupado. Espera un momento."
                    else "No se pudo buscar. Comprueba tu conexión.",
                )
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val array = JSONArray(body)
            val places = ArrayList<PlaceResult>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val latitude = item.optString("lat").toDoubleOrNull() ?: continue
                val longitude = item.optString("lon").toDoubleOrNull() ?: continue
                val displayName = item.optString("display_name").trim()
                val name = item.optString("name").trim().ifEmpty {
                    displayName.substringBefore(",").trim()
                }
                if (name.isEmpty() || displayName.isEmpty()) continue
                places.add(
                    PlaceResult(
                        name = name,
                        displayName = displayName,
                        latitude = latitude,
                        longitude = longitude,
                    ),
                )
            }
            return places
        } finally {
            connection.disconnect()
        }
    }

    private fun offlineFetchedRoute(
        offlineRoute: () -> RouteResponse?,
        offlineOsm: OfflineOsmProvider?,
        options: RouteOptions,
    ): FetchedRoute {
        val response = offlineRoute() ?: throw IOException("Sin ruta sin conexión.")
        if (!options.profile.motorized) {
            return FetchedRoute(
                route = response.route,
                alternates = response.alternates,
                variants = response.variants,
            )
        }
        fun enrich(source: RouteResult): RouteResult {
            val localData = runCatching { offlineOsm?.load(source) }.getOrNull() ?: return source
            return runCatching {
                OsmRoadData.enrichLocal(source, localData)
            }.getOrElse { source }
        }
        val primary = enrich(response.route)
        fun enrichVariant(variant: RouteVariant): RouteVariant = variant.copy(
            route = if (variant.route === response.route) primary else enrich(variant.route),
        )
        return FetchedRoute(
            route = primary,
            alternates = response.alternates.map { if (it === response.route) primary else enrich(it) },
            variants = response.variants.map(::enrichVariant),
        )
    }

    private fun fetchRoute(
        fromLatitude: Double,
        fromLongitude: Double,
        toLatitude: Double,
        toLongitude: Double,
        options: RouteOptions,
        offlineOsm: OfflineOsmProvider?,
    ): FetchedRoute {
        val payload = buildRouteRequestBody(
            fromLatitude, fromLongitude, toLatitude, toLongitude, options,
        )

        val connection = openConnection(URL(VALHALLA_ROUTE_URL)).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        val body = try {
            connection.outputStream.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = connection.errorStream
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                Log.w(TAG, "Valhalla respondió $code: ${errorBody.take(300)}")
                val errorObject = runCatching { JSONObject(errorBody) }.getOrNull()
                val errorCode = errorObject?.optInt("error_code", 0) ?: 0
                val message = when {
                    code == 429 -> "El servicio de rutas está ocupado. Espera un momento."
                    errorCode == 442 || errorCode == 443 ->
                        "No se encontró una ruta para ese destino."
                    else -> "No se pudo calcular la ruta. Inténtalo de nuevo."
                }
                throw IOException(message)
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
        val root = JSONObject(body)
        val route = parseRouteRoot(root)
        val alternates = parseAlternates(root)
        // En bicicleta o a pie no se añaden radares, carriles ni límites de velocidad.
        if (!options.profile.motorized) return FetchedRoute(route, alternates = alternates)
        // Los datos guardados se aplican al instante; Overpass se consulta en segundo plano.
        val localData = runCatching { offlineOsm?.load(route) }.getOrNull()
        fun applyLocal(source: RouteResult): RouteResult = if (localData != null) {
            runCatching { OsmRoadData.enrichLocal(source, localData) }.getOrElse { error ->
                Log.w(TAG, "No se pudieron aplicar datos OSM guardados: ${error.message}")
                source
            }
        } else {
            source
        }
        val initialRoute = applyLocal(route)
        val initialAlternates = alternates.map { applyLocal(it) }
        return FetchedRoute(
            route = initialRoute,
            baseRoute = route,
            localData = localData,
            alternates = initialAlternates,
        )
    }

    private fun parseRouteRoot(root: JSONObject): RouteResult {
        val trip = root.optJSONObject("trip")
            ?: throw IOException("La respuesta del servicio de rutas no es válida.")
        return parseTrip(trip)
    }

    private fun parseAlternates(root: JSONObject): List<RouteResult> {
        val array = root.optJSONArray("alternates") ?: return emptyList()
        val result = ArrayList<RouteResult>(array.length())
        for (index in 0 until array.length()) {
            val alternate = array.optJSONObject(index) ?: continue
            val trip = alternate.optJSONObject("trip") ?: continue
            val parsed = runCatching { parseTrip(trip) }.getOrNull() ?: continue
            result.add(parsed)
        }
        return result
    }

    private fun parseTrip(trip: JSONObject): RouteResult {
        if (trip.optInt("status", 0) != 0) {
            throw IOException("No se encontró una ruta para ese destino.")
        }
        val legs = trip.optJSONArray("legs")
        val leg = legs?.optJSONObject(0)
            ?: throw IOException("La ruta no tiene recorrido.")
        val geometry = decodePolyline(leg.optString("shape"), precision = 6)
        if (geometry.size < 2) {
            throw IOException("La ruta no tiene recorrido.")
        }

        val cumulative = DoubleArray(geometry.size)
        for (index in 1 until geometry.size) {
            cumulative[index] = cumulative[index - 1] +
                haversineMeters(geometry[index - 1], geometry[index])
        }
        val totalDistance = cumulative.last()

        val steps = ArrayList<RouteStep>()
        val maneuvers = leg.optJSONArray("maneuvers") ?: JSONArray()
        for (index in 0 until maneuvers.length()) {
            val maneuver = maneuvers.optJSONObject(index) ?: continue
            val beginIndex = maneuver.optInt("begin_shape_index", 0)
                .coerceIn(0, geometry.lastIndex)
            val endIndex = maneuver.optInt("end_shape_index", beginIndex)
                .coerceIn(beginIndex, geometry.lastIndex)
            val type = maneuver.optInt("type", 0)
            val instruction = maneuver.optString("instruction").trim()
                .ifEmpty { defaultInstruction(type) }
            val lengthKm = maneuver.optDouble("length", Double.NaN)
            val lengthMeters = if (lengthKm.isFinite() && lengthKm >= 0.0) {
                lengthKm * 1000.0
            } else {
                cumulative[endIndex] - cumulative[beginIndex]
            }
            val timeSeconds = maneuver.optDouble("time", 0.0)
                .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val speedLimit = maneuver.optDouble("speed_limit", Double.NaN)
                .takeIf { it.isFinite() && it > 0.0 }
                ?.toInt()
            val laneHint = maneuver.optString("lane_hint").trim().takeIf { it.isNotEmpty() }
            val signpost = (maneuver.optString("signpost").trim().ifEmpty {
                maneuver.optString("sign_text").trim()
            }).takeIf { it.isNotEmpty() }
            steps.add(
                RouteStep(
                    type = type,
                    instruction = instruction,
                    streetName = maneuver.optJSONArray("street_names")?.optString(0)
                        ?.takeIf { it.isNotBlank() },
                    startDistanceMeters = cumulative[beginIndex],
                    endDistanceMeters = cumulative[endIndex],
                    lengthMeters = lengthMeters,
                    timeSeconds = timeSeconds,
                    verbalAlert = maneuver.optString("verbal_transition_alert_instruction")
                        .trim().takeIf { it.isNotEmpty() },
                    verbalPre = maneuver.optString("verbal_pre_transition_instruction")
                        .trim().takeIf { it.isNotEmpty() },
                    verbalSuccinct = maneuver.optString("verbal_succinct_transition_instruction")
                        .trim().takeIf { it.isNotEmpty() },
                    verbalPost = maneuver.optString("verbal_post_transition_instruction")
                        .trim().takeIf { it.isNotEmpty() },
                    speedLimitKmh = speedLimit,
                    laneHint = laneHint,
                    signpost = signpost,
                ),
            )
        }
        if (steps.isEmpty()) {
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
        }

        val summary = trip.optJSONObject("summary") ?: leg.optJSONObject("summary")
        val summaryTime = summary?.optDouble("time", 0.0)
            ?.takeIf { it.isFinite() && it > 0.0 }
        val durationSeconds = summaryTime ?: steps.sumOf { it.timeSeconds }

        return RouteResult(
            geometry = geometry,
            steps = steps,
            distanceMeters = totalDistance,
            durationSeconds = durationSeconds,
            hasToll = summary?.optBoolean("has_toll", false) == true,
            hasHighway = summary?.optBoolean("has_highway", false) == true,
            hasFerry = summary?.optBoolean("has_ferry", false) == true,
        )
    }

    private fun defaultInstruction(type: Int): String = when (type) {
        4, 5, 6, 39 -> "Llegada a tu destino."
        else -> "Sigue la ruta."
    }

    private fun openConnection(url: URL): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept-Language", "es")
        }

    /** Decodifica el trazado de Valhalla (polyline con precisión 1e-6). */
    private fun decodePolyline(encoded: String, precision: Int): List<LatLng> {
        if (encoded.isEmpty()) return emptyList()
        val factor = 10.0.pow(precision)
        val points = ArrayList<LatLng>()
        var index = 0
        var latitude = 0L
        var longitude = 0L

        fun readDelta(): Long {
            var shift = 0
            var result = 0L
            while (index < encoded.length) {
                val byte = encoded[index++].code - 63
                result = result or ((byte and 0x1f).toLong() shl shift)
                shift += 5
                if (byte < 0x20) break
            }
            return if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
        }

        while (index < encoded.length) {
            latitude += readDelta()
            longitude += readDelta()
            points.add(LatLng(latitude / factor, longitude / factor))
        }
        return points
    }
}

/** Cuerpo JSON de la petición a Valhalla. No usa APIs de Android para probarlo en JVM. */
internal fun buildRouteRequestBody(
    fromLatitude: Double,
    fromLongitude: Double,
    toLatitude: Double,
    toLongitude: Double,
    options: RouteOptions,
): String {
    val costing = options.profile.costing
    val costingOptions = LinkedHashMap<String, Any?>()
    // Las opciones de evitación solo aplican a perfiles motorizados.
    if (options.profile.motorized) {
        if (options.avoidTolls || options.economical) costingOptions["use_tolls"] = 0.0
        if (options.scenic && !options.avoidTolls && !options.economical) {
            costingOptions["use_tolls"] = 0.2
        }
        if (options.avoidHighways || options.scenic) {
            costingOptions["use_highways"] = 0.0
        } else if (options.economical) {
            costingOptions["use_highways"] = 0.4
        }
        if (options.economical) costingOptions["top_speed"] = 100
        if (options.avoidFerries) costingOptions["use_ferry"] = 0.0
        if (options.avoidUnpaved) costingOptions["use_tracks"] = 0.0
        if (options.avoidTunnels) costingOptions["tunnel_penalty"] = 3600
    }
    if (options.profile == VehicleProfile.HIKING) {
        // Senderos de montaña: permite hasta la dificultad máxima SAC (6) y prefiere
        // colinas y senderos frente a caminos pavimentados.
        costingOptions["max_hiking_difficulty"] = 6
        costingOptions["use_hills"] = 1.0
        costingOptions["use_tracks"] = 1.0
    }
    if (options.shortest) costingOptions["shortest"] = true

    val request = LinkedHashMap<String, Any?>()
    request["locations"] = listOf(
        mapOf("lat" to fromLatitude, "lon" to fromLongitude),
        mapOf("lat" to toLatitude, "lon" to toLongitude),
    )
    request["costing"] = costing
    request["language"] = "es-ES"
    request["units"] = "kilometers"
    if (options.alternates > 0) {
        request["alternates"] = options.alternates.coerceAtMost(3)
    }
    if (costingOptions.isNotEmpty()) {
        request["costing_options"] = mapOf(costing to costingOptions)
    }
    return toJson(request)
}

/** Devuelve las variantes ya clasificadas o las deriva de las alternativas en línea. */
internal fun routeVariantsFor(
    response: RouteResponse,
    profileRoute: RouteResult,
    profile: VehicleProfile,
): List<RouteVariant> {
    if (response.variants.isNotEmpty()) {
        return response.variants.map { variant ->
            RouteVariant(
                kind = variant.kind,
                route = if (variant.route === response.route) {
                    profileRoute
                } else {
                    variant.route.forVehicleProfile(profile)
                },
            )
        }
    }
    return buildRouteVariants(
        profileRoute,
        response.alternates.map { it.forVehicleProfile(profile) },
    )
}

/**
 * Marca la variante de la ruta principal con el tipo elegido en Ajustes > Ruta
 * (económica o escénica) y recorta a «alternativa» las demás de ese mismo tipo.
 */
internal fun labelPrimaryVariant(
    variants: List<RouteVariant>,
    primaryRoute: RouteResult,
    kind: RouteVariantKind?,
): List<RouteVariant> {
    if (kind == null) return variants
    if (variants.none { it.route === primaryRoute }) return variants
    return variants.map { variant ->
        when {
            variant.route === primaryRoute -> variant.copy(kind = kind)
            variant.kind == kind -> variant.copy(kind = RouteVariantKind.ALTERNATIVE)
            else -> variant
        }
    }
}

/**
 * Elige las variantes útiles entre la ruta principal y las alternativas de Valhalla:
 * más rápida (tiempo), más corta (distancia) y económica (sin peajes).
 */
internal fun buildRouteVariants(
    primary: RouteResult,
    alternates: List<RouteResult>,
): List<RouteVariant> {
    val candidates = listOf(primary) + alternates
    val result = ArrayList<RouteVariant>()
    val fastest = candidates.minByOrNull { it.durationSeconds } ?: primary
    result.add(RouteVariant(RouteVariantKind.FASTEST, fastest))
    val shortest = candidates.minByOrNull { it.distanceMeters }
    if (shortest != null && shortest !== fastest &&
        shortest.distanceMeters < fastest.distanceMeters - 20.0
    ) {
        result.add(RouteVariant(RouteVariantKind.SHORTEST, shortest))
    }
    val economical = candidates
        .filter { !it.hasToll }
        .minByOrNull { it.durationSeconds }
    if (economical != null && result.none { it.route === economical }) {
        result.add(RouteVariant(RouteVariantKind.ECONOMICAL, economical))
    }
    for (candidate in candidates) {
        if (result.none { it.route === candidate }) {
            result.add(RouteVariant(RouteVariantKind.ALTERNATIVE, candidate))
        }
    }
    return result
}

private fun toJson(value: Any?): String = when (value) {
    null -> "null"
    is Boolean, is Number -> value.toString()
    is String -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    is Map<*, *> -> value.entries.joinToString(",", "{", "}") { (key, item) ->
        toJson(key.toString()) + ":" + toJson(item)
    }
    is Iterable<*> -> value.joinToString(",", "[", "]") { toJson(it) }
    else -> toJson(value.toString())
}
