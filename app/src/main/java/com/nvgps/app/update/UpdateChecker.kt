package com.nvgps.app.update

import android.util.Log
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckResult {
    data class UpToDate(val latestVersion: String? = null) : UpdateCheckResult()
    data class Available(val latestVersion: String, val url: String) : UpdateCheckResult()
    object NoReleases : UpdateCheckResult()
    object Error : UpdateCheckResult()
}

/** Comprueba si hay una versión nueva publicada en GitHub Releases. */
object UpdateChecker {
    private const val TAG = "NvGpsUpdate"
    internal const val RELEASES_API_URL =
        "https://api.github.com/repos/earenbaz80/Noriq/releases/latest"
    const val RELEASES_URL = "https://github.com/earenbaz80/Noriq/releases"
    private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"

    data class LatestRelease(val version: String, val url: String)

    /** Se puede reemplazar en tests para no usar la red. */
    internal var latestReleaseFetcher: () -> LatestRelease? = { fetchLatestRelease() }

    fun check(currentVersion: String): UpdateCheckResult {
        val release = try {
            latestReleaseFetcher()
        } catch (error: Exception) {
            runCatching {
                Log.w(TAG, "No se pudo comprobar la actualización: ${error.message}")
            }
            return UpdateCheckResult.Error
        } ?: return UpdateCheckResult.NoReleases
        val latest = normalizeVersion(release.version)
        val current = normalizeVersion(currentVersion)
        if (latest.isEmpty() || current.isEmpty()) return UpdateCheckResult.Error
        return if (compareVersions(latest, current) > 0) {
            UpdateCheckResult.Available(release.version, release.url)
        } else {
            UpdateCheckResult.UpToDate(release.version)
        }
    }

    private fun fetchLatestRelease(): LatestRelease? {
        val connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            val code = connection.responseCode
            if (code == 404) return null
            if (code !in 200..299) throw IOException("GitHub respondió HTTP $code")
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val version = json.optString("tag_name").trim().ifBlank {
                json.optString("name").trim()
            }
            if (version.isEmpty()) return null
            val url = json.optString("html_url").trim().ifBlank { RELEASES_URL }
            return LatestRelease(version, url)
        } finally {
            connection.disconnect()
        }
    }

    /** Deja solo la parte numérica de la versión: «v0.9.2-beta» pasa a «0.9.2». */
    internal fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        return Regex("^\\d+(?:\\.\\d+)*").find(trimmed)?.value ?: ""
    }

    /** Compara versiones numéricas separadas por puntos. Devuelve >0 si [a] es mayor que [b]. */
    internal fun compareVersions(a: String, b: String): Int {
        val partsA = a.split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = b.split('.').map { it.toIntOrNull() ?: 0 }
        val size = maxOf(partsA.size, partsB.size)
        for (index in 0 until size) {
            val diff = partsA.getOrElse(index) { 0 } - partsB.getOrElse(index) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }
}
