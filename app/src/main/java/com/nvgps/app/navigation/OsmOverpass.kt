package com.nvgps.app.navigation

import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Cliente mínimo de Overpass API para consultar datos de OpenStreetMap (ODbL).
 * Se usan instancias públicas con uso moderado y un presupuesto de tiempo total.
 */
object OsmOverpass {
    private const val TAG = "NvGpsOverpass"
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"

    private val ENDPOINTS = listOf(
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.openstreetmap.fr/api/interpreter",
        "https://overpass.osm.ch/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    )

    /**
     * Envía [query] y devuelve el cuerpo JSON. Prueba los servidores públicos en
     * orden sin superar [budgetMs] en total. Lanza IOException si todos fallan.
     */
    fun query(query: String, budgetMs: Long, readTimeoutMs: Int = 6_000): String {
        val deadlineNanos = System.nanoTime() + budgetMs * 1_000_000L
        var lastError: IOException? = null
        for (endpoint in ENDPOINTS) {
            val remainingMs = ((deadlineNanos - System.nanoTime()) / 1_000_000L).toInt()
            if (remainingMs < 500) break
            val connectTimeout = remainingMs.coerceAtMost(3_500)
            val readTimeout = remainingMs.coerceAtMost(readTimeoutMs)
            try {
                return post(endpoint, query, connectTimeout, readTimeout)
            } catch (error: IOException) {
                lastError = error
                Log.w(TAG, "Overpass no respondió en $endpoint: ${error.message}")
            } catch (error: RuntimeException) {
                lastError = IOException(error.message, error)
                Log.w(TAG, "Respuesta no válida de $endpoint: ${error.message}")
            }
        }
        throw lastError ?: IOException("El servicio de datos de OpenStreetMap no está disponible.")
    }

    private fun post(
        endpoint: String,
        query: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): String {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
        }
        try {
            val payload = "data=" + URLEncoder.encode(query, "UTF-8")
            connection.outputStream.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Overpass respondió HTTP $code")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (!body.trimStart().startsWith("{")) {
                throw IOException("Overpass devolvió una respuesta no JSON")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }
}
