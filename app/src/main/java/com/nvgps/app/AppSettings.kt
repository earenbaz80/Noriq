package com.nvgps.app

import android.content.Context
import com.nvgps.app.navigation.PlaceResult
import com.nvgps.app.navigation.VehicleProfile
import org.json.JSONArray
import org.json.JSONObject

/** Preferencias locales de la app: idioma, voz y lugares favoritos. */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var language: String
        get() = normalizeLanguage(prefs.getString(KEY_LANGUAGE, LANGUAGE_SPANISH))
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, normalizeLanguage(value)).apply()
        }

    var voiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_VOICE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_VOICE, value).apply()
        }

    var dashcamEnabled: Boolean
        get() = prefs.getBoolean(KEY_DASHCAM, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DASHCAM, value).apply()
        }

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        set(value) {
            prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()
        }

    var buildings3D: Boolean
        get() = prefs.getBoolean(KEY_BUILDINGS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_BUILDINGS, value).apply()
        }

    var reliefEnabled: Boolean
        get() = prefs.getBoolean(KEY_RELIEF, true)
        set(value) {
            prefs.edit().putBoolean(KEY_RELIEF, value).apply()
        }

    var topoMap: Boolean
        get() = prefs.getBoolean(KEY_TOPO_MAP, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TOPO_MAP, value).apply()
        }

    var radarWarnings: Boolean
        get() = prefs.getBoolean(KEY_RADAR, true)
        set(value) {
            prefs.edit().putBoolean(KEY_RADAR, value).apply()
        }

    var laneWarnings: Boolean
        get() = prefs.getBoolean(KEY_LANE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LANE, value).apply()
        }

    var autoReroute: Boolean
        get() = prefs.getBoolean(KEY_AUTO_REROUTE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_REROUTE, value).apply()
        }

    var avoidTolls: Boolean
        get() = prefs.getBoolean(KEY_AVOID_TOLLS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AVOID_TOLLS, value).apply()
        }

    var avoidHighways: Boolean
        get() = prefs.getBoolean(KEY_AVOID_HIGHWAYS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AVOID_HIGHWAYS, value).apply()
        }

    var avoidFerries: Boolean
        get() = prefs.getBoolean(KEY_AVOID_FERRIES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AVOID_FERRIES, value).apply()
        }

    var avoidUnpaved: Boolean
        get() = prefs.getBoolean(KEY_AVOID_UNPAVED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AVOID_UNPAVED, value).apply()
        }

    var avoidTunnels: Boolean
        get() = prefs.getBoolean(KEY_AVOID_TUNNELS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AVOID_TUNNELS, value).apply()
        }

    var routeType: String
        get() = normalizeRouteType(prefs.getString(KEY_ROUTE_TYPE, ROUTE_FASTEST))
        set(value) {
            prefs.edit().putString(KEY_ROUTE_TYPE, normalizeRouteType(value)).apply()
        }

    var autozoomEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTOZOOM, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTOZOOM, value).apply()
        }

    var liveAlternativesEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIVE_ALTERNATIVES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LIVE_ALTERNATIVES, value).apply()
        }

    var showPlacesOnRoute: Boolean
        get() = prefs.getBoolean(KEY_PLACES_ROUTE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_PLACES_ROUTE, value).apply()
        }

    var signColorByCountry: Boolean
        get() = prefs.getBoolean(KEY_SIGN_COLOR, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SIGN_COLOR, value).apply()
        }

    var vehicleProfile: String
        get() = normalizeProfile(prefs.getString(KEY_VEHICLE_PROFILE, PROFILE_CAR))
        set(value) {
            prefs.edit().putString(KEY_VEHICLE_PROFILE, normalizeProfile(value)).apply()
        }

    var timeFormat24h: Boolean
        get() = prefs.getBoolean(KEY_TIME_24H, true)
        set(value) {
            prefs.edit().putBoolean(KEY_TIME_24H, value).apply()
        }

    var unitsMode: String
        get() = normalizeUnits(prefs.getString(KEY_UNITS, UNITS_AUTO))
        set(value) {
            prefs.edit().putString(KEY_UNITS, normalizeUnits(value)).apply()
        }

    var mapTheme: String
        get() = normalizeTheme(prefs.getString(KEY_MAP_THEME, THEME_AUTO))
        set(value) {
            prefs.edit().putString(KEY_MAP_THEME, normalizeTheme(value)).apply()
        }

    var showPois: Boolean
        get() = prefs.getBoolean(KEY_SHOW_POIS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_POIS, value).apply()
        }

    var showHouseNumbers: Boolean
        get() = prefs.getBoolean(KEY_SHOW_HOUSE_NUMBERS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_HOUSE_NUMBERS, value).apply()
        }

    var showRadarsOnMap: Boolean
        get() = prefs.getBoolean(KEY_SHOW_RADARS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_RADARS, value).apply()
        }

    var showSpeedLimitsOnMap: Boolean
        get() = prefs.getBoolean(KEY_SHOW_LIMITS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_LIMITS, value).apply()
        }

    var showTrafficSignals: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SIGNALS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_SIGNALS, value).apply()
        }

    var showRoadEvents: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ROAD_EVENTS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_ROAD_EVENTS, value).apply()
        }

    var showTachometer: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TACHOMETER, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_TACHOMETER, value).apply()
        }

    var routeBarEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROUTE_BAR, true)
        set(value) {
            prefs.edit().putBoolean(KEY_ROUTE_BAR, value).apply()
        }

    var locationMarker: String
        get() = normalizeMarker(prefs.getString(KEY_LOCATION_MARKER, MARKER_AUTO))
        set(value) {
            prefs.edit().putString(KEY_LOCATION_MARKER, normalizeMarker(value)).apply()
        }

    /** Si ya se pidió el permiso de ubicación al usuario. */
    var locationPermissionRequested: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_PERMISSION_REQUESTED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCATION_PERMISSION_REQUESTED, value).apply()
        }

    /** Última ubicación conocida: se usa como centro inicial del mapa. */
    var lastLocationLatitude: Double
        get() = prefs.getString(KEY_LAST_LAT, null)?.toDoubleOrNull() ?: Double.NaN
        set(value) {
            prefs.edit().putString(KEY_LAST_LAT, value.toString()).apply()
        }

    var lastLocationLongitude: Double
        get() = prefs.getString(KEY_LAST_LON, null)?.toDoubleOrNull() ?: Double.NaN
        set(value) {
            prefs.edit().putString(KEY_LAST_LON, value.toString()).apply()
        }

    var overspeedAlert: Boolean
        get() = prefs.getBoolean(KEY_OVERSPEED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_OVERSPEED, value).apply()
        }

    var overspeedMargin: String
        get() = normalizeOverspeedMargin(prefs.getString(KEY_OVERSPEED_MARGIN, OVERSPEED_MARGIN_5))
        set(value) {
            prefs.edit().putString(KEY_OVERSPEED_MARGIN, normalizeOverspeedMargin(value)).apply()
        }

    var overspeedVoice: Boolean
        get() = prefs.getBoolean(KEY_OVERSPEED_VOICE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_OVERSPEED_VOICE, value).apply()
        }

    var showCompass: Boolean
        get() = prefs.getBoolean(KEY_SHOW_COMPASS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_COMPASS, value).apply()
        }

    var showScale: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SCALE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_SCALE, value).apply()
        }

    var showStreetNames: Boolean
        get() = prefs.getBoolean(KEY_SHOW_STREET_NAMES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_STREET_NAMES, value).apply()
        }

    var showPlaceNames: Boolean
        get() = prefs.getBoolean(KEY_SHOW_PLACE_NAMES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_PLACE_NAMES, value).apply()
        }

    var startView: String
        get() = normalizeStartView(prefs.getString(KEY_START_VIEW, START_VIEW_3D))
        set(value) {
            prefs.edit().putString(KEY_START_VIEW, normalizeStartView(value)).apply()
        }

    var mapOrientation: String
        get() = normalizeOrientation(prefs.getString(KEY_MAP_ORIENTATION, ORIENT_HEADING))
        set(value) {
            prefs.edit().putString(KEY_MAP_ORIENTATION, normalizeOrientation(value)).apply()
        }

    var showZoomButtons: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ZOOM_BUTTONS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_ZOOM_BUTTONS, value).apply()
        }

    var poiCategories: Set<String>
        get() {
            val stored = prefs.getStringSet(KEY_POI_CATEGORIES, null) ?: return POI_CATEGORIES
            return stored.filter { it in POI_CATEGORIES }.toSet()
        }
        set(value) {
            val normalized = value.filter { it in POI_CATEGORIES }.toSet()
            prefs.edit().putStringSet(KEY_POI_CATEGORIES, normalized).apply()
        }

    fun loadFavorites(): List<PlaceResult> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val name = item.optString("name").trim()
                    val displayName = item.optString("displayName")
                    val latitude = item.optDouble("latitude", Double.NaN)
                    val longitude = item.optDouble("longitude", Double.NaN)
                    if (name.isNotBlank() && latitude.isFinite() && longitude.isFinite()) {
                        add(PlaceResult(name, displayName, latitude, longitude))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveFavorites(places: List<PlaceResult>) {
        val array = JSONArray()
        places.forEach { place ->
            array.put(
                JSONObject()
                    .put("name", place.name)
                    .put("displayName", place.displayName)
                    .put("latitude", place.latitude)
                    .put("longitude", place.longitude),
            )
        }
        prefs.edit().putString(KEY_FAVORITES, array.toString()).apply()
    }

    companion object {
        const val LANGUAGE_SPANISH = "es"
        const val LANGUAGE_ENGLISH = "en"
        const val LANGUAGE_GERMAN = "de"
        const val LANGUAGE_FRENCH = "fr"
        const val LANGUAGE_ITALIAN = "it"
        const val LANGUAGE_RUSSIAN = "ru"
        const val LANGUAGE_JAPANESE = "ja"
        private val SUPPORTED_LANGUAGES = setOf(
            LANGUAGE_SPANISH,
            LANGUAGE_ENGLISH,
            LANGUAGE_GERMAN,
            LANGUAGE_FRENCH,
            LANGUAGE_ITALIAN,
            LANGUAGE_RUSSIAN,
            LANGUAGE_JAPANESE,
        )
        const val UNITS_AUTO = "auto"
        const val UNITS_METRIC = "metric"
        const val UNITS_IMPERIAL = "imperial"
        const val THEME_AUTO = "auto"
        const val THEME_DAY = "day"
        const val THEME_NIGHT = "night"
        const val MARKER_AUTO = "auto"
        const val MARKER_ARROW = "arrow"
        const val MARKER_CAR = "car"
        const val MARKER_MOTORCYCLE = "motorcycle"
        const val MARKER_BICYCLE = "bicycle"
        const val MARKER_SCOOTER = "scooter"
        const val MARKER_TRANSIT = "transit"
        const val MARKER_HIKING = "hiking"
        const val MARKER_PERSON = "person"
        const val MARKER_DOT = "dot"
        const val ORIENT_NORTH = "north"
        const val ORIENT_HEADING = "heading"
        const val ROUTE_FASTEST = "fastest"
        const val ROUTE_SHORTEST = "shortest"
        const val ROUTE_ECONOMICAL = "economical"
        const val ROUTE_SCENIC = "scenic"
        const val PROFILE_CAR = "car"
        const val PROFILE_MOTORCYCLE = "motorcycle"
        const val PROFILE_BICYCLE = "bicycle"
        const val PROFILE_PEDESTRIAN = "pedestrian"
        const val PROFILE_HIKING = "hiking"
        const val PROFILE_TRANSIT = "transit"
        private val POI_CATEGORIES = setOf(
            "food",
            "fuel",
            "parking",
            "lodging",
            "health",
            "shopping",
            "transit",
            "leisure",
        )
        const val START_VIEW_3D = "3d"
        const val START_VIEW_2D = "2d"
        const val OVERSPEED_MARGIN_5 = "5"
        const val OVERSPEED_MARGIN_10 = "10"
        const val OVERSPEED_MARGIN_15 = "15"
        private val MARKER_STYLES = setOf(
            MARKER_ARROW,
            MARKER_CAR,
            MARKER_MOTORCYCLE,
            MARKER_BICYCLE,
            MARKER_SCOOTER,
            MARKER_TRANSIT,
            MARKER_HIKING,
            MARKER_PERSON,
            MARKER_DOT,
        )

        private const val PREFS_NAME = "noriq_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_VOICE = "voice_enabled"
        private const val KEY_DASHCAM = "dashcam_enabled"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_BUILDINGS = "buildings_3d"
        private const val KEY_RELIEF = "relief_3d"
        private const val KEY_TOPO_MAP = "topo_map"
        private const val KEY_RADAR = "radar_warnings"
        private const val KEY_LANE = "lane_warnings"
        private const val KEY_AUTO_REROUTE = "auto_reroute"
        private const val KEY_AVOID_TOLLS = "avoid_tolls"
        private const val KEY_AVOID_HIGHWAYS = "avoid_highways"
        private const val KEY_AVOID_FERRIES = "avoid_ferries"
        private const val KEY_TIME_24H = "time_24h"
        private const val KEY_UNITS = "units_mode"
        private const val KEY_MAP_THEME = "map_theme"
        private const val KEY_SHOW_POIS = "show_pois"
        private const val KEY_SHOW_HOUSE_NUMBERS = "show_house_numbers"
        private const val KEY_SHOW_RADARS = "show_radars_map"
        private const val KEY_SHOW_LIMITS = "show_limits_map"
        private const val KEY_SHOW_SIGNALS = "show_signals_map"
        private const val KEY_SHOW_ROAD_EVENTS = "show_road_events_map"
        private const val KEY_SHOW_TACHOMETER = "show_tachometer"
        private const val KEY_ROUTE_BAR = "route_bar_enabled"
        private const val KEY_LOCATION_MARKER = "location_marker"
        private const val KEY_LAST_LAT = "last_location_lat"
        private const val KEY_LAST_LON = "last_location_lon"
        private const val KEY_LOCATION_PERMISSION_REQUESTED = "location_permission_requested"
        private const val KEY_OVERSPEED = "overspeed_alert"
        private const val KEY_OVERSPEED_MARGIN = "overspeed_margin"
        private const val KEY_OVERSPEED_VOICE = "overspeed_voice"
        private const val KEY_SHOW_COMPASS = "show_compass"
        private const val KEY_SHOW_SCALE = "show_scale"
        private const val KEY_SHOW_STREET_NAMES = "show_street_names"
        private const val KEY_SHOW_PLACE_NAMES = "show_place_names"
        private const val KEY_START_VIEW = "start_view"
        private const val KEY_MAP_ORIENTATION = "map_orientation"
        private const val KEY_SHOW_ZOOM_BUTTONS = "show_zoom_buttons"
        private const val KEY_AVOID_UNPAVED = "avoid_unpaved"
        private const val KEY_AVOID_TUNNELS = "avoid_tunnels"
        private const val KEY_ROUTE_TYPE = "route_type"
        private const val KEY_AUTOZOOM = "autozoom_enabled"
        private const val KEY_LIVE_ALTERNATIVES = "live_alternatives"
        private const val KEY_PLACES_ROUTE = "places_on_route"
        private const val KEY_SIGN_COLOR = "sign_color_by_country"
        private const val KEY_VEHICLE_PROFILE = "vehicle_profile"
        private const val KEY_POI_CATEGORIES = "poi_categories"

        fun normalizeLanguage(tag: String?): String {
            val code = tag?.trim()
                ?.substringBefore('-')
                ?.substringBefore('_')
                ?.lowercase()
            return if (code != null && code in SUPPORTED_LANGUAGES) code else LANGUAGE_SPANISH
        }

        fun normalizeUnits(mode: String?): String = when (mode) {
            UNITS_METRIC -> UNITS_METRIC
            UNITS_IMPERIAL -> UNITS_IMPERIAL
            else -> UNITS_AUTO
        }

        fun normalizeTheme(mode: String?): String = when (mode) {
            THEME_DAY -> THEME_DAY
            THEME_NIGHT -> THEME_NIGHT
            else -> THEME_AUTO
        }

        fun normalizeMarker(mode: String?): String =
            if (mode != null && mode in MARKER_STYLES) mode else MARKER_AUTO

        private val PROFILE_FOLLOWING_MARKERS = setOf(
            MARKER_AUTO,
            MARKER_CAR,
            MARKER_MOTORCYCLE,
            MARKER_BICYCLE,
            MARKER_TRANSIT,
            MARKER_HIKING,
            MARKER_PERSON,
        )

        /** El marcador cambia con el modo si es automático o un icono de perfil. */
        fun markerFollowsProfile(mode: String?): Boolean =
            normalizeMarker(mode) in PROFILE_FOLLOWING_MARKERS

        /**
         * Al arrancar: si el marcador guardado es un icono de perfil y no corresponde
         * al modo activo, pasa a automático. Los marcadores fijos no cambian.
         */
        fun syncMarkerWithProfile(mode: String?, profileKey: String?): String {
            val marker = normalizeMarker(mode)
            if (marker == MARKER_AUTO || marker !in PROFILE_FOLLOWING_MARKERS) return marker
            return if (marker == resolveMarkerStyle(MARKER_AUTO, profileKey)) marker else MARKER_AUTO
        }

        /**
         * Icono visible en el mapa: el modo automático muestra la flecha de posición
         * mientras se explora y cambia al icono del perfil activo al navegar.
         */
        fun resolveMapMarkerStyle(mode: String?, profileKey: String?, navigating: Boolean): String {
            val marker = normalizeMarker(mode)
            if (marker == MARKER_AUTO) {
                return if (navigating) resolveMarkerStyle(MARKER_AUTO, profileKey) else MARKER_ARROW
            }
            return marker
        }

        /** Icono del marcador: el automático sigue el perfil de navegación activo. */
        fun resolveMarkerStyle(mode: String?, profileKey: String?): String {
            val marker = normalizeMarker(mode)
            if (marker != MARKER_AUTO) return marker
            return when (VehicleProfile.fromKey(profileKey)) {
                VehicleProfile.CAR -> MARKER_CAR
                VehicleProfile.MOTORCYCLE -> MARKER_MOTORCYCLE
                VehicleProfile.BICYCLE -> MARKER_BICYCLE
                VehicleProfile.PEDESTRIAN -> MARKER_PERSON
                VehicleProfile.HIKING -> MARKER_HIKING
                VehicleProfile.TRANSIT -> MARKER_TRANSIT
            }
        }

        fun normalizeOrientation(mode: String?): String =
            if (mode == ORIENT_NORTH) ORIENT_NORTH else ORIENT_HEADING

        fun normalizeRouteType(mode: String?): String = when (mode) {
            ROUTE_SHORTEST -> ROUTE_SHORTEST
            ROUTE_ECONOMICAL -> ROUTE_ECONOMICAL
            ROUTE_SCENIC -> ROUTE_SCENIC
            else -> ROUTE_FASTEST
        }

        fun normalizeStartView(mode: String?): String =
            if (mode == START_VIEW_2D) START_VIEW_2D else START_VIEW_3D

        fun normalizeOverspeedMargin(mode: String?): String = when (mode) {
            OVERSPEED_MARGIN_10 -> OVERSPEED_MARGIN_10
            OVERSPEED_MARGIN_15 -> OVERSPEED_MARGIN_15
            else -> OVERSPEED_MARGIN_5
        }

        fun overspeedMarginPercent(mode: String?): Int = normalizeOverspeedMargin(mode).toInt()

        fun normalizeProfile(mode: String?): String = VehicleProfile.fromKey(mode).key

        fun useMetric(unitsMode: String, countryMetric: Boolean?): Boolean = when (normalizeUnits(unitsMode)) {
            UNITS_METRIC -> true
            UNITS_IMPERIAL -> false
            else -> countryMetric ?: true
        }

        fun favoriteKey(place: PlaceResult): String =
            "${place.latitude},${place.longitude},${place.name}"
    }
}
