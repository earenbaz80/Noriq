package com.nvgps.app.offline

import com.nvgps.app.navigation.PlaceResult
import org.json.JSONArray
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToLong

/** Lugar guardado en el índice sin conexión de una zona descargada. */
data class OfflinePlace(
    val name: String,
    val displayName: String,
    val latitude: Double,
    val longitude: Double,
)

/** Búsqueda local sobre los lugares guardados; no usa red. */
object OfflineSearch {
    fun search(places: List<OfflinePlace>, query: String, limit: Int = 30): List<PlaceResult> {
        val tokens = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val joined = tokens.joinToString(" ")
        val seen = HashSet<String>()
        val ranked = ArrayList<Pair<Int, OfflinePlace>>()
        for (place in places) {
            val normalizedName = normalize(place.name)
            val normalizedDisplay = normalize(place.displayName)
            val haystack = "$normalizedName $normalizedDisplay"
            if (!tokens.all { haystack.contains(it) }) continue
            val latKey = (place.latitude * 10_000.0).roundToLong()
            val lonKey = (place.longitude * 10_000.0).roundToLong()
            if (!seen.add("$normalizedName|$latKey|$lonKey")) continue
            val score = when {
                normalizedName == joined -> 0
                normalizedName.startsWith(tokens[0]) -> 1
                tokens.all { normalizedName.contains(it) } -> 2
                else -> 3
            }
            ranked.add(score to place)
        }
        return ranked
            .sortedWith(
                compareBy<Pair<Int, OfflinePlace>> { it.first }
                    .thenBy { it.second.name.length }
                    .thenBy { it.second.name.lowercase(Locale.ROOT) },
            )
            .take(limit)
            .map { (_, place) ->
                PlaceResult(
                    name = place.name,
                    displayName = place.displayName,
                    latitude = place.latitude,
                    longitude = place.longitude,
                )
            }
    }

    /** Pasa a minúsculas y quita tildes para comparar búsquedas. */
    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(
            text.trim().lowercase(Locale.ROOT),
            Normalizer.Form.NFD,
        )
        return decomposed
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}

/** Serializa el índice compacto de lugares de una zona. */
object OfflinePlaceCodec {
    fun encode(places: List<OfflinePlace>): String {
        val array = JSONArray()
        for (place in places) {
            array.put(
                JSONArray()
                    .put(place.name)
                    .put(place.displayName)
                    .put(place.latitude)
                    .put(place.longitude),
            )
        }
        return array.toString()
    }

    fun decode(text: String): List<OfflinePlace> {
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        val result = ArrayList<OfflinePlace>(array.length())
        for (index in 0 until array.length()) {
            val row = array.optJSONArray(index) ?: continue
            val name = row.optString(0).trim()
            val displayName = row.optString(1).trim()
            val latitude = row.optDouble(2, Double.NaN)
            val longitude = row.optDouble(3, Double.NaN)
            if (name.isEmpty() || !latitude.isFinite() || !longitude.isFinite()) continue
            result.add(
                OfflinePlace(
                    name = name,
                    displayName = displayName.ifEmpty { name },
                    latitude = latitude,
                    longitude = longitude,
                ),
            )
        }
        return result
    }
}

/**
 * Crea el índice de lugares de una zona a partir de las teselas vectoriales
 * OpenMapTiles ya descargadas (capas `place`, `poi` y `transportation_name`).
 * No necesita red ni consultas adicionales; funciona con cualquier zona.
 */
object OfflineTileIndex {
    private const val MAX_NAMED = 6000
    private const val MAX_STREETS = 2000
    private val ROAD_CLASSES = setOf(
        "motorway", "trunk", "primary", "secondary", "tertiary", "minor",
        "service", "track", "path", "road", "pedestrian", "residential",
        "living_street", "unclassified", "motorway_link", "trunk_link",
        "primary_link", "secondary_link", "tertiary_link",
    )

    fun build(
        store: OfflineStore,
        plan: OfflinePlan,
        zoneName: String,
        tilePrefix: String = "",
    ): List<OfflinePlace> {
        val vectorTiles = plan.tiles.filter { it.layer == OfflineTileLayer.VECTOR }
        if (vectorTiles.isEmpty()) return emptyList()
        val maxZoom = vectorTiles.maxOf { it.z }
        val includeStreets = plan.maxVectorZoom >= 13
        val named = LinkedHashMap<String, OfflinePlace>()
        val streets = LinkedHashMap<String, OfflinePlace>()
        for (tile in vectorTiles) {
            if (tile.z != maxZoom) continue
            if (named.size >= MAX_NAMED && (!includeStreets || streets.size >= MAX_STREETS)) break
            val bytes = runCatching {
                store.fileFor(tilePrefix + tile.relativePath).readBytes()
            }.getOrNull() ?: continue
            val features = runCatching { VectorTileParser.parse(bytes) }.getOrNull() ?: continue
            for (feature in features) {
                val name = (feature.tags["name"] ?: feature.tags["name:es"])
                    ?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                val latitude = VectorTileParser.tileLatitude(
                    tile.z, tile.y, feature.pointY, feature.extent,
                )
                val longitude = VectorTileParser.tileLongitude(
                    tile.z, tile.x, feature.pointX, feature.extent,
                )
                if (!latitude.isFinite() || !longitude.isFinite()) continue
                if (latitude !in -85.0..85.0 || longitude !in -180.0..180.0) continue
                when (feature.layer) {
                    "place" -> addNamed(
                        named, name, latitude, longitude,
                        mapOf("place" to (feature.tags["class"] ?: "place")),
                        zoneName, 3,
                    )
                    "poi" -> addNamed(
                        named, name, latitude, longitude,
                        poiLabelTags(feature.tags["class"], feature.tags["subclass"]),
                        zoneName, 4,
                    )
                    "transportation_name" -> {
                        if (!includeStreets || streets.size >= MAX_STREETS) continue
                        val roadClass = feature.tags["class"].orEmpty().lowercase(Locale.ROOT)
                        if (roadClass !in ROAD_CLASSES) continue
                        val key = OfflineSearch.normalize(name)
                        if (key.isEmpty() || key in streets) continue
                        streets[key] = OfflinePlace(
                            name = name.take(120),
                            displayName = buildDisplayName(name, mapOf("highway" to roadClass), zoneName).take(200),
                            latitude = latitude,
                            longitude = longitude,
                        )
                    }
                }
            }
        }
        val result = ArrayList<OfflinePlace>(named.size + streets.size)
        result.addAll(named.values)
        result.addAll(streets.values)
        return result
    }

    private fun addNamed(
        target: MutableMap<String, OfflinePlace>,
        name: String,
        latitude: Double,
        longitude: Double,
        labelTags: Map<String, String>,
        zoneName: String,
        decimals: Int,
    ) {
        if (target.size >= MAX_NAMED) return
        val key = "${OfflineSearch.normalize(name)}|${roundCoord(latitude, decimals)}|" +
            roundCoord(longitude, decimals)
        if (key in target) return
        target[key] = OfflinePlace(
            name = name.take(120),
            displayName = buildDisplayName(name, labelTags, zoneName).take(200),
            latitude = latitude,
            longitude = longitude,
        )
    }

    private fun roundCoord(value: Double, decimals: Int): Long {
        val factor = when (decimals) {
            3 -> 1_000.0
            4 -> 10_000.0
            else -> 1_000.0
        }
        return (value * factor).roundToLong()
    }

    private fun poiLabelTags(rawClass: String?, rawSubclass: String?): Map<String, String> {
        val cls = rawClass.orEmpty().trim().lowercase(Locale.ROOT)
        val sub = rawSubclass.orEmpty().trim().lowercase(Locale.ROOT)
        val detail = sub.ifEmpty { cls }
        if (detail.isEmpty()) return emptyMap()
        return when {
            cls == "grocery" -> mapOf("shop" to "supermarket")
            cls == "shop" || sub in SHOP_LABELS -> mapOf("shop" to detail)
            cls == "lodging" || cls == "tourism" || cls == "attraction" ||
                cls == "museum" || cls == "hotel" -> mapOf("tourism" to detail)
            cls == "leisure" || cls == "park" || cls == "sports" ||
                cls == "pitch" || cls == "playground" || cls == "garden" ->
                mapOf("leisure" to detail)
            cls == "railway" || cls == "rail" -> mapOf("railway" to detail)
            cls == "bus" || cls == "transport" || cls == "public_transport" ||
                cls == "ferry" || cls == "aerialway" -> mapOf("public_transport" to detail)
            cls == "historic" || cls == "monument" -> mapOf("historic" to detail)
            else -> mapOf("amenity" to detail)
        }
    }

    internal fun buildDisplayName(name: String, tags: Map<String, String>, zoneName: String): String {
        val parts = ArrayList<String>()
        categoryLabel(tags)?.let { parts.add(it) }
        val locality = tags["addr:city"] ?: zoneName
        if (locality.isNotBlank() && !locality.equals(name, ignoreCase = true)) {
            parts.add(locality)
        }
        return parts.joinToString(" · ").ifBlank { name }
    }

    internal fun categoryLabel(tags: Map<String, String>): String? {
        tags["amenity"]?.let { value -> return AMENITY_LABELS[value] ?: readable(value) }
        tags["shop"]?.let { value -> return SHOP_LABELS[value] ?: "Tienda" }
        tags["tourism"]?.let { value -> return TOURISM_LABELS[value] ?: "Turismo" }
        tags["leisure"]?.let { value -> return LEISURE_LABELS[value] ?: "Ocio" }
        tags["historic"]?.let { return "Monumento" }
        tags["public_transport"]?.let { value ->
            return when (value) {
                "platform", "stop_position", "bus_stop" -> "Parada"
                "station" -> "Estación"
                else -> "Transporte"
            }
        }
        tags["railway"]?.let { value ->
            return if (value == "station" || value == "halt") "Estación" else "Ferrocarril"
        }
        tags["healthcare"]?.let { return "Salud" }
        tags["office"]?.let { return "Oficina" }
        tags["place"]?.let { value -> return PLACE_LABELS[value] ?: readable(value) }
        tags["highway"]?.let { value ->
            return if (value == "bus_stop") "Parada" else "Calle"
        }
        return null
    }

    private fun readable(value: String): String =
        value.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) }

    private val PLACE_LABELS = mapOf(
        "city" to "Ciudad",
        "town" to "Pueblo",
        "village" to "Aldea",
        "hamlet" to "Caserío",
        "suburb" to "Barrio",
        "neighbourhood" to "Barrio",
        "quarter" to "Barrio",
        "locality" to "Localidad",
        "municipality" to "Municipio",
        "county" to "Comarca",
        "state" to "Región",
        "country" to "País",
        "continent" to "Continente",
        "island" to "Isla",
    )
    private val AMENITY_LABELS = mapOf(
        "restaurant" to "Restaurante",
        "cafe" to "Cafetería",
        "bar" to "Bar",
        "pub" to "Pub",
        "fast_food" to "Comida rápida",
        "pharmacy" to "Farmacia",
        "hospital" to "Hospital",
        "clinic" to "Clínica",
        "doctors" to "Médico",
        "dentist" to "Dentista",
        "bank" to "Banco",
        "atm" to "Cajero",
        "fuel" to "Gasolinera",
        "charging_station" to "Cargador",
        "parking" to "Aparcamiento",
        "school" to "Colegio",
        "university" to "Universidad",
        "library" to "Biblioteca",
        "police" to "Policía",
        "post_office" to "Correos",
        "townhall" to "Ayuntamiento",
        "place_of_worship" to "Lugar de culto",
        "marketplace" to "Mercado",
        "supermarket" to "Supermercado",
        "bus_station" to "Estación de autobuses",
        "cinema" to "Cine",
        "theatre" to "Teatro",
        "museum" to "Museo",
        "fire_station" to "Bomberos",
        "community_centre" to "Centro comunitario",
        "kindergarten" to "Guardería",
        "college" to "Instituto",
        "veterinary" to "Veterinario",
        "drinking_water" to "Agua potable",
        "toilets" to "Aseos",
        "shelter" to "Refugio",
        "bus_stop" to "Parada",
    )
    private val SHOP_LABELS = mapOf(
        "supermarket" to "Supermercado",
        "bakery" to "Panadería",
        "butcher" to "Carnicería",
        "convenience" to "Tienda",
        "clothes" to "Tienda de ropa",
        "clothing_store" to "Tienda de ropa",
        "mall" to "Centro comercial",
        "department_store" to "Grandes almacenes",
        "electronics" to "Electrónica",
        "hardware" to "Ferretería",
        "doityourself" to "Ferretería",
        "books" to "Librería",
        "florist" to "Floristería",
        "greengrocer" to "Frutería",
        "beverages" to "Bebidas",
        "chemist" to "Droguería",
        "mobile_phone" to "Móviles",
        "hairdresser" to "Peluquería",
        "bicycle" to "Bicicletas",
        "sports" to "Deportes",
        "furniture" to "Muebles",
        "gift" to "Regalos",
        "optician" to "Óptica",
        "jewelry" to "Joyería",
        "shoes" to "Zapatería",
        "confectionery" to "Confitería",
        "pastry" to "Pastelería",
        "seafood" to "Pescadería",
        "wine" to "Bodega",
        "car" to "Coches",
        "car_repair" to "Taller",
        "pet" to "Mascotas",
    )
    private val TOURISM_LABELS = mapOf(
        "hotel" to "Hotel",
        "hostel" to "Albergue",
        "guest_house" to "Casa de huéspedes",
        "apartment" to "Apartamento",
        "camp_site" to "Camping",
        "museum" to "Museo",
        "attraction" to "Atracción",
        "viewpoint" to "Mirador",
        "information" to "Información",
        "artwork" to "Obra de arte",
        "zoo" to "Zoológico",
        "theme_park" to "Parque temático",
        "picnic_site" to "Área de pícnic",
    )
    private val LEISURE_LABELS = mapOf(
        "park" to "Parque",
        "garden" to "Jardín",
        "playground" to "Parque infantil",
        "sports_centre" to "Centro deportivo",
        "fitness_centre" to "Gimnasio",
        "stadium" to "Estadio",
        "pitch" to "Instalación deportiva",
        "swimming_pool" to "Piscina",
        "water_park" to "Parque acuático",
        "golf_course" to "Campo de golf",
        "dog_park" to "Parque canino",
        "nature_reserve" to "Reserva natural",
    )
}
