package com.nvgps.app.navigation

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Crea notas anónimas en OpenStreetMap para avisar de un dato incorrecto, por
 * ejemplo un límite de velocidad. Usa la API pública de notas (sin clave) y no
 * requiere usuario. La nota queda para que la revise la comunidad de OSM.
 */
object OsmNotesApi {
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"
    private const val NOTES_ENDPOINT = "https://api.openstreetmap.org/api/0.6/notes"
    private const val MAX_TEXT_LENGTH = 900

    internal fun buildUrl(latitude: Double, longitude: Double, text: String): String {
        val encoded = URLEncoder.encode(text.trim().take(MAX_TEXT_LENGTH), "UTF-8")
        return "$NOTES_ENDPOINT?lat=$latitude&lon=$longitude&text=$encoded"
    }

    /** Envía la nota. Devuelve true si OpenStreetMap la aceptó. */
    fun report(latitude: Double, longitude: Double, text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        val connection = try {
            (URL(buildUrl(latitude, longitude, clean)).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/xml")
            }
        } catch (_: IOException) {
            return false
        }
        try {
            connection.outputStream.use { }
            return connection.responseCode in 200..299
        } catch (_: IOException) {
            return false
        } finally {
            connection.disconnect()
        }
    }
}
