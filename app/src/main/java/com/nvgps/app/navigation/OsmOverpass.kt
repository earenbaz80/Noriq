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
    private const val CONNECT_CAP_MS = 1_500
    private const val PER_ENDPOINT_MIN_MS = 1_500L

    private val ENDPOINTS = listOf(
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.osm.ch/api/interpreter",
        "https://overpass.openstreetmap.fr/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    )

    private val EMPTY_ELEMENTS = Regex("\"elements\"\\s*:\\s*\\[\\s*\\]")

    /**
     * Envía [query] y devuelve el cuerpo JSON. Prueba los servidores públicos en
     * orden sin superar [budgetMs] en total. Cada servidor recibe como máximo la
     * mitad del presupuesto para dejar tiempo a los respaldos. Un servidor que
     * responde sin elementos (por ejemplo, un extracto regional fuera de su zona)
     * no gana: se guarda como último recurso y se sigue con el próximo. Lanza
     * IOException si todos fallan.
     */
    fun query(query: String, budgetMs: Long, readTimeoutMs: Int = 6_000): String {
        val deadlineNanos = System.nanoTime() + budgetMs * 1_000_000L
        val perEndpointMs = (budgetMs / 2).coerceAtLeast(PER_ENDPOINT_MIN_MS)
        var lastError: IOException? = null
        var emptyFallback: String? = null
        for (endpoint in ENDPOINTS) {
            val remainingMs = ((deadlineNanos - System.nanoTime()) / 1_000_000L).toInt()
            if (remainingMs < 500) break
            val capMs = minOf(remainingMs.toLong(), perEndpointMs, readTimeoutMs.toLong()).toInt()
            val connectTimeout = capMs.coerceAtMost(CONNECT_CAP_MS)
            val readTimeout = capMs
            try {
                val body = post(endpoint, query, connectTimeout, readTimeout)
                if (isEmpty(body)) {
                    if (emptyFallback == null) emptyFallback = body
                    Log.w(TAG, "Overpass no tiene datos en $endpoint")
                    continue
                }
                Log.i(TAG, "Overpass respondió desde $endpoint")
                return body
            } catch (error: IOException) {
                lastError = error
                Log.w(TAG, "Overpass no respondió en $endpoint: ${error.message}")
            } catch (error: RuntimeException) {
                lastError = IOException(error.message, error)
                Log.w(TAG, "Respuesta no válida de $endpoint: ${error.message}")
            }
        }
        if (emptyFallback != null) return emptyFallback
        throw lastError ?: IOException("El servicio de datos de OpenStreetMap no está disponible.")
    }

    private fun isEmpty(body: String): Boolean =
        !body.contains("\"elements\"") || EMPTY_ELEMENTS.containsMatchIn(body)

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
