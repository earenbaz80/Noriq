package com.nvgps.app.navigation

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory
import java.util.Locale
import kotlin.math.max

data class GpxTrack(
    val name: String?,
    val points: List<LatLng>,
)

/** Lectura y escritura de rutas en GPX 1.1 sin dependencias externas. */
object GpxCodec {
    private const val MAX_POINTS = 20_000

    fun exportGpx(route: RouteResult, name: String): String {
        val safeName = xmlEscape(name.trim().ifEmpty { "Ruta Noriq" })
        val points = route.geometry.take(MAX_POINTS)
        val builder = StringBuilder(points.size * 52 + 512)
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        builder.append("<gpx version=\"1.1\" creator=\"Noriq\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        builder.append("  <metadata><name>").append(safeName).append("</name></metadata>\n")
        builder.append("  <trk><name>").append(safeName).append("</name><trkseg>\n")
        points.forEach { point ->
            builder.append("    <trkpt lat=\"")
                .append(String.format(Locale.US, "%.6f", point.latitude))
                .append("\" lon=\"")
                .append(String.format(Locale.US, "%.6f", point.longitude))
                .append("\"></trkpt>\n")
        }
        builder.append("  </trkseg></trk>\n</gpx>\n")
        return builder.toString()
    }

    fun parse(xml: String): GpxTrack? {
        if (xml.isBlank()) return null
        val document = runCatching {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = false
            runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            factory.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        }.getOrNull() ?: return null

        val trkpts = collectPoints(document.getElementsByTagName("trkpt"))
        val rtepts = collectPoints(document.getElementsByTagName("rtept"))
        val wpts = collectPoints(document.getElementsByTagName("wpt"))
        val points = when {
            trkpts.size >= 2 -> trkpts
            rtepts.size >= 2 -> rtepts
            wpts.size >= 2 -> wpts
            else -> return null
        }
        val name = firstText(document, listOf("trk", "rte", "metadata"), "name")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        return GpxTrack(name = name, points = points.take(MAX_POINTS))
    }

    /** Convierte un trazo GPX en una ruta navegable con una sola guía de llegada. */
    fun toRoute(track: GpxTrack): RouteResult {
        val geometry = track.points
        var distance = 0.0
        for (index in 1 until geometry.size) {
            distance += haversineMeters(geometry[index - 1], geometry[index])
        }
        // Velocidad media estimada para la llegada si el GPX no trae tiempos.
        val duration = if (distance > 0.0) distance / (50_000.0 / 3600.0) else 0.0
        val steps = listOf(
            RouteStep(
                type = 0,
                instruction = "Sigue la ruta importada.",
                streetName = null,
                startDistanceMeters = 0.0,
                endDistanceMeters = max(0.0, distance),
                lengthMeters = distance,
                timeSeconds = duration,
            ),
            RouteStep(
                type = 4,
                instruction = "Llegada a tu destino.",
                streetName = null,
                startDistanceMeters = distance,
                endDistanceMeters = distance,
                lengthMeters = 0.0,
                timeSeconds = 0.0,
            ),
        )
        return RouteResult(
            geometry = geometry,
            steps = steps,
            distanceMeters = distance,
            durationSeconds = duration,
            isImported = true,
        )
    }

    private fun collectPoints(nodes: org.w3c.dom.NodeList): List<LatLng> {
        val points = ArrayList<LatLng>(nodes.length)
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            val lat = element.getAttribute("lat").trim().toDoubleOrNull() ?: continue
            val lon = element.getAttribute("lon").trim().toDoubleOrNull() ?: continue
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            points.add(LatLng(latitude = lat, longitude = lon))
        }
        return points
    }

    private fun firstText(
        document: org.w3c.dom.Document,
        parents: List<String>,
        childTag: String,
    ): String? {
        for (parentTag in parents) {
            val parentNodes = document.getElementsByTagName(parentTag)
            for (index in 0 until parentNodes.length) {
                val parent = parentNodes.item(index) as? Element ?: continue
                val children = parent.getElementsByTagName(childTag)
                for (childIndex in 0 until children.length) {
                    val text = children.item(childIndex).textContent?.trim()
                    if (!text.isNullOrEmpty()) return text
                }
            }
        }
        return null
    }

    private fun xmlEscape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}
