package com.nvgps.app.offline

import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.FileInputStream

/**
 * Sirve los archivos descargados al WebView en
 * https://appassets.androidplatform.net/offline/...
 */
class OfflinePathHandler(private val store: OfflineStore) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse {
        val decoded = Uri.decode(path.removePrefix("/"))
        if (decoded.isBlank() || decoded.contains("..")) return notFound()
        val file = runCatching { store.fileFor(decoded) }.getOrNull() ?: return notFound()
        if (!file.isFile) return notFound()

        val mimeType = when (file.extension.lowercase()) {
            "pbf" -> "application/x-protobuf"
            "webp" -> "image/webp"
            "png" -> "image/png"
            "json" -> "application/json"
            else -> "application/octet-stream"
        }
        val headers = mapOf(
            "Cache-Control" to "no-cache",
            "Access-Control-Allow-Origin" to "*",
        )
        return try {
            WebResourceResponse(
                mimeType,
                null,
                200,
                "OK",
                headers,
                FileInputStream(file),
            )
        } catch (_: Exception) {
            notFound()
        }
    }

    private fun notFound(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        404,
        "Not Found",
        mapOf("Cache-Control" to "no-store"),
        ByteArrayInputStream(ByteArray(0)),
    )
}
