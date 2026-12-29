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

        private const val PREFS_NAME = "noriq_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_VOICE = "voice_enabled"
        private const val KEY_DASHCAM = "dashcam_enabled"
        private const val KEY_FAVORITES = "favorites"

        fun normalizeLanguage(tag: String?): String =
            if (tag == LANGUAGE_ENGLISH) LANGUAGE_ENGLISH else LANGUAGE_SPANISH

        fun favoriteKey(place: PlaceResult): String =
            "${place.latitude},${place.longitude},${place.name}"
    }
}
