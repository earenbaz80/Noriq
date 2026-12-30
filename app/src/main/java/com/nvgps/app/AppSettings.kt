package com.nvgps.app

import android.content.Context
import com.nvgps.app.navigation.PlaceResult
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
        const val UNITS_AUTO = "auto"
        const val UNITS_METRIC = "metric"
        const val UNITS_IMPERIAL = "imperial"

        private const val PREFS_NAME = "noriq_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_VOICE = "voice_enabled"
        private const val KEY_DASHCAM = "dashcam_enabled"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_BUILDINGS = "buildings_3d"
        private const val KEY_RELIEF = "relief_3d"
        private const val KEY_RADAR = "radar_warnings"
        private const val KEY_LANE = "lane_warnings"
        private const val KEY_AUTO_REROUTE = "auto_reroute"
        private const val KEY_AVOID_TOLLS = "avoid_tolls"
        private const val KEY_AVOID_HIGHWAYS = "avoid_highways"
        private const val KEY_AVOID_FERRIES = "avoid_ferries"
        private const val KEY_TIME_24H = "time_24h"
        private const val KEY_UNITS = "units_mode"

        fun normalizeLanguage(tag: String?): String =
            if (tag == LANGUAGE_ENGLISH) LANGUAGE_ENGLISH else LANGUAGE_SPANISH

        fun normalizeUnits(mode: String?): String = when (mode) {
            UNITS_METRIC -> UNITS_METRIC
            UNITS_IMPERIAL -> UNITS_IMPERIAL
            else -> UNITS_AUTO
        }

        fun useMetric(unitsMode: String, countryMetric: Boolean?): Boolean = when (normalizeUnits(unitsMode)) {
            UNITS_METRIC -> true
            UNITS_IMPERIAL -> false
            else -> countryMetric ?: true
        }

        fun favoriteKey(place: PlaceResult): String =
            "${place.latitude},${place.longitude},${place.name}"
    }
}
