package com.nvgps.app.navigation

import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** Parada o punto de un tramo de transporte público. */
data class TransitStopRef(
    val name: String,
    val stopId: String?,
    val latitude: Double,
    val longitude: Double,
    val track: String? = null,
)

/** Parada intermedia con sus horas de paso. */
data class TransitStopTime(
    val stop: TransitStopRef,
    val arrivalEpochMillis: Long?,
    val departureEpochMillis: Long?,
    val scheduledArrivalEpochMillis: Long?,
    val scheduledDepartureEpochMillis: Long?,
)

/** Tramo de una ruta: caminando o en un transporte público concreto. */
data class TransitLeg(
    val mode: String,
    val from: TransitStopRef,
    val to: TransitStopRef,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val scheduledStartEpochMillis: Long,
    val scheduledEndEpochMillis: Long,
    val durationSeconds: Int,
    val distanceMeters: Double,
    val line: String?,
    val headsign: String?,
    val agency: String?,
    val routeColor: String?,
    val realTime: Boolean,
    val cancelled: Boolean,
    val geometry: List<LatLng>,
    val intermediateStops: List<TransitStopTime> = emptyList(),
) {
    val isTransit: Boolean get() = !isWalkOrBikeMode(mode)
}

/** Itinerario completo de transporte público. */
data class TransitItinerary(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val durationSeconds: Int,
    val transfers: Int,
    val legs: List<TransitLeg>,
) {
    /** Conexiones entre transportes públicos: una menos que los tramos en transporte. */
    val connections: Int
        get() = (legs.count { it.isTransit } - 1).coerceAtLeast(0)

    val hasTransit: Boolean get() = legs.any { it.isTransit }
}

/** Línea que pasa por una parada. */
data class TransitLine(
    val name: String,
    val mode: String,
    val headsign: String?,
    val color: String?,
    val agency: String?,
)

/** Próxima salida de una parada. */
data class TransitDeparture(
    val line: String,
    val mode: String,
    val headsign: String?,
    val departureEpochMillis: Long,
    val scheduledEpochMillis: Long,
    val realTime: Boolean,
    val color: String?,
    val agency: String?,
    val platform: String?,
    val cancelled: Boolean,
)

/** Horarios y líneas de una parada. */
data class TransitStopInfo(
    val name: String,
    val stopId: String,
    val latitude: Double,
    val longitude: Double,
    val lines: List<TransitLine>,
    val departures: List<TransitDeparture>,
)

/** Tiempo estimado de un modo para el destino actual. */
data class ModeEstimate(
    val durationSeconds: Int? = null,
    val connections: Int? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

/** Estado de la ficha de una parada seleccionada. */
data class TransitStopUiState(
    val stopId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val loading: Boolean = true,
    val info: TransitStopInfo? = null,
    val error: String? = null,
)

private fun isWalkOrBikeMode(mode: String): Boolean = when (mode.uppercase(Locale.US)) {
    "WALK", "BIKE", "BICYCLE", "CAR", "OD_TRIP" -> true
    else -> false
}

private fun optText(obj: JSONObject?, key: String): String? {
    if (obj == null || obj.isNull(key)) return null
    val value = obj.optString(key, "").trim()
    return value.takeIf { it.isNotEmpty() }
}

private fun optNumber(obj: JSONObject?, key: String): Double? {
    if (obj == null || obj.isNull(key)) return null
    val value = obj.optDouble(key, Double.NaN)
    return value.takeIf { it.isFinite() }
}

private fun parseEpochMillis(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Instant.parse(value).toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        .getOrNull()
}

private fun parseStop(obj: JSONObject?): TransitStopRef? {
    val latitude = optNumber(obj, "lat") ?: return null
    val longitude = optNumber(obj, "lon") ?: return null
    val stopId = optText(obj, "stopId")
    val name = optText(obj, "name") ?: stopId ?: "Parada"
    return TransitStopRef(
        name = name,
        stopId = stopId,
        latitude = latitude,
        longitude = longitude,
        track = optText(obj, "track"),
    )
}

private fun parseIntermediateStops(array: JSONArray?): List<TransitStopTime> {
    if (array == null) return emptyList()
    val result = ArrayList<TransitStopTime>(array.length())
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val stop = parseStop(item) ?: continue
        result.add(
            TransitStopTime(
                stop = stop,
                arrivalEpochMillis = parseEpochMillis(optText(item, "arrival")),
                departureEpochMillis = parseEpochMillis(optText(item, "departure")),
                scheduledArrivalEpochMillis = parseEpochMillis(optText(item, "scheduledArrival")),
                scheduledDepartureEpochMillis = parseEpochMillis(optText(item, "scheduledDeparture")),
            ),
        )
    }
    return result
}

/** Decodifica el trazado de MOTIS (polyline con precisión 1e-7). */
internal fun decodeTransitPolyline(encoded: String, precision: Int = 7): List<LatLng> {
    if (encoded.isEmpty()) return emptyList()
    var factor = 1.0
    repeat(precision) { factor *= 10.0 }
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

private fun parseTransitLeg(leg: JSONObject): TransitLeg? {
    val mode = optText(leg, "mode")?.uppercase(Locale.US) ?: return null
    val fromObj = leg.optJSONObject("from") ?: return null
    val toObj = leg.optJSONObject("to") ?: return null
    val from = parseStop(fromObj) ?: return null
    val to = parseStop(toObj) ?: return null
    val start = parseEpochMillis(optText(leg, "startTime"))
        ?: parseEpochMillis(optText(fromObj, "departure"))
        ?: return null
    val end = parseEpochMillis(optText(leg, "endTime"))
        ?: parseEpochMillis(optText(toObj, "arrival"))
        ?: start
    val scheduledStart = parseEpochMillis(optText(leg, "scheduledStartTime"))
        ?: parseEpochMillis(optText(fromObj, "scheduledDeparture"))
        ?: start
    val scheduledEnd = parseEpochMillis(optText(leg, "scheduledEndTime"))
        ?: parseEpochMillis(optText(toObj, "scheduledArrival"))
        ?: end
    val duration = leg.optInt("duration", ((end - start) / 1000L).toInt())
        .coerceAtLeast(0)
    val encoded = leg.optJSONObject("legGeometry")?.let { optText(it, "points") }.orEmpty()
    val geometry = decodeTransitPolyline(encoded).takeIf { it.size >= 2 }
        ?: listOf(LatLng(from.latitude, from.longitude), LatLng(to.latitude, to.longitude))
    val line = optText(leg, "displayName")
        ?: optText(leg, "routeShortName")
        ?: optText(leg, "routeLongName")
    return TransitLeg(
        mode = mode,
        from = from,
        to = to,
        startEpochMillis = start,
        endEpochMillis = end,
        scheduledStartEpochMillis = scheduledStart,
        scheduledEndEpochMillis = scheduledEnd,
        durationSeconds = duration,
        distanceMeters = optNumber(leg, "distance") ?: 0.0,
        line = line,
        headsign = optText(leg, "headsign") ?: optText(leg, "tripHeadsign"),
        agency = optText(leg, "agencyName"),
        routeColor = optText(leg, "routeColor"),
        realTime = leg.optBoolean("realTime", false),
        cancelled = leg.optBoolean("cancelled", false),
        geometry = geometry,
        intermediateStops = parseIntermediateStops(leg.optJSONArray("intermediateStops")),
    )
}

/** Lee la respuesta de `/api/v1/plan` de Transitous/MOTIS. */
internal fun parseTransitPlan(body: String): List<TransitItinerary> {
    val root = JSONObject(body)
    val array = root.optJSONArray("itineraries") ?: return emptyList()
    val result = ArrayList<TransitItinerary>(array.length())
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val rawLegs = item.optJSONArray("legs") ?: continue
        val legs = ArrayList<TransitLeg>(rawLegs.length())
        for (legIndex in 0 until rawLegs.length()) {
            val leg = rawLegs.optJSONObject(legIndex) ?: continue
            parseTransitLeg(leg)?.let { legs.add(it) }
        }
        if (legs.isEmpty()) continue
        val start = parseEpochMillis(optText(item, "startTime")) ?: legs.first().startEpochMillis
        val end = parseEpochMillis(optText(item, "endTime")) ?: legs.last().endEpochMillis
        val duration = item.optInt("duration", ((end - start) / 1000L).toInt())
            .coerceAtLeast(0)
        result.add(
            TransitItinerary(
                startEpochMillis = start,
                endEpochMillis = end,
                durationSeconds = duration,
                transfers = item.optInt("transfers", 0).coerceAtLeast(0),
                legs = legs,
            ),
        )
    }
    return result
}

/** Lee la respuesta de `/api/v6/stoptimes` de Transitous/MOTIS. */
internal fun parseTransitStopTimes(
    body: String,
    fallbackName: String,
    fallbackLatitude: Double,
    fallbackLongitude: Double,
): TransitStopInfo {
    val root = JSONObject(body)
    val place = root.optJSONObject("place")
    val name = optText(place, "name") ?: fallbackName
    val stopId = optText(place, "stopId") ?: ""
    val latitude = optNumber(place, "lat") ?: fallbackLatitude
    val longitude = optNumber(place, "lon") ?: fallbackLongitude
    val array = root.optJSONArray("stopTimes") ?: JSONArray()
    val departures = ArrayList<TransitDeparture>()
    val lines = LinkedHashMap<String, TransitLine>()
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val stopPlace = item.optJSONObject("place") ?: continue
        val departure = parseEpochMillis(optText(stopPlace, "departure"))
            ?: parseEpochMillis(optText(stopPlace, "scheduledDeparture"))
            ?: continue
        val scheduled = parseEpochMillis(optText(stopPlace, "scheduledDeparture")) ?: departure
        val mode = optText(item, "mode")?.uppercase(Locale.US) ?: "OTHER"
        val line = optText(item, "displayName")
            ?: optText(item, "routeShortName")
            ?: optText(item, "routeLongName")
            ?: continue
        val headsign = optText(item, "headsign")
        val color = optText(item, "routeColor")
        val agency = optText(item, "agencyName")
        val cancelled = item.optBoolean("cancelled", false) ||
            item.optBoolean("tripCancelled", false) ||
            stopPlace.optBoolean("cancelled", false)
        departures.add(
            TransitDeparture(
                line = line,
                mode = mode,
                headsign = headsign,
                departureEpochMillis = departure,
                scheduledEpochMillis = scheduled,
                realTime = item.optBoolean("realTime", false),
                color = color,
                agency = agency,
                platform = optText(stopPlace, "track"),
                cancelled = cancelled,
            ),
        )
        val key = "$mode|$line"
        if (!lines.containsKey(key)) {
            lines[key] = TransitLine(line, mode, headsign, color, agency)
        }
    }
    departures.sortBy { it.departureEpochMillis }
    return TransitStopInfo(
        name = name,
        stopId = stopId,
        latitude = latitude,
        longitude = longitude,
        lines = lines.values.toList(),
        departures = departures,
    )
}

/** Descarta itinerarios sin transporte público si hay alguno con transporte. */
internal fun selectTransitItineraries(all: List<TransitItinerary>): List<TransitItinerary> {
    val withTransit = all.filter { it.hasTransit && it.legs.isNotEmpty() }
    val source = if (withTransit.isNotEmpty()) withTransit else all.filter { it.legs.isNotEmpty() }
    return source.take(4)
}

private fun polylineDistance(points: List<LatLng>): Double {
    if (points.size < 2) return 0.0
    var total = 0.0
    for (index in 1 until points.size) {
        total += haversineMeters(points[index - 1], points[index])
    }
    return total
}

/** Convierte un itinerario en la ruta que dibuja el mapa y usa la navegación. */
fun TransitItinerary.toRouteResult(
    walkTemplate: String,
    transitTemplate: String,
    arrivalText: String,
): RouteResult {
    val geometry = ArrayList<LatLng>()
    val steps = ArrayList<RouteStep>()
    var cumulative = 0.0
    for (leg in legs) {
        for (point in leg.geometry) {
            if (geometry.isEmpty() || geometry.last() != point) geometry.add(point)
        }
        val legDistance = if (leg.distanceMeters > 0.0 && leg.distanceMeters.isFinite()) {
            leg.distanceMeters
        } else {
            polylineDistance(leg.geometry)
        }
        val instruction = if (leg.isTransit) {
            String.format(
                Locale.US,
                transitTemplate,
                leg.line ?: leg.mode.lowercase(Locale.US),
                leg.headsign ?: leg.to.name,
                leg.to.name,
            )
        } else {
            String.format(Locale.US, walkTemplate, leg.to.name)
        }
        val legSeconds = if (leg.durationSeconds > 0) {
            leg.durationSeconds.toDouble()
        } else {
            ((leg.endEpochMillis - leg.startEpochMillis).coerceAtLeast(0L)) / 1000.0
        }
        steps.add(
            RouteStep(
                type = if (leg.isTransit) 18 else 1,
                instruction = instruction,
                streetName = leg.line?.takeIf { leg.isTransit },
                startDistanceMeters = cumulative,
                endDistanceMeters = cumulative + legDistance,
                lengthMeters = legDistance,
                timeSeconds = legSeconds,
            ),
        )
        cumulative += legDistance
    }
    if (geometry.size < 2) {
        val first = legs.firstOrNull()?.from
        val last = legs.lastOrNull()?.to
        if (first != null && last != null) {
            geometry.clear()
            geometry.add(LatLng(first.latitude, first.longitude))
            geometry.add(LatLng(last.latitude, last.longitude))
        }
    }
    steps.add(
        RouteStep(
            type = 4,
            instruction = arrivalText,
            streetName = null,
            startDistanceMeters = cumulative,
            endDistanceMeters = cumulative,
            lengthMeters = 0.0,
            timeSeconds = 0.0,
        ),
    )
    return RouteResult(
        geometry = geometry,
        steps = steps,
        distanceMeters = cumulative,
        durationSeconds = durationSeconds.toDouble().coerceAtLeast(0.0),
    )
}
