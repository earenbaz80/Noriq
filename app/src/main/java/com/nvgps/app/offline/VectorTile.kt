package com.nvgps.app.offline

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

/** Elemento con nombre extraído de una tesela vectorial Mapbox/MapLibre. */
data class VectorTileFeature(
    val layer: String,
    val tags: Map<String, String>,
    val geometryType: Int,
    val pointX: Double,
    val pointY: Double,
    val extent: Int,
)

/**
 * Lector mínimo de teselas vectoriales (formato Mapbox Vector Tile 2.x,
 * protocolo protobuf) sin dependencias externas. Solo extrae las capas y
 * etiquetas necesarias para el índice de búsqueda sin conexión.
 */
object VectorTileParser {
    private const val WIRE_VARINT = 0
    private const val WIRE_FIXED64 = 1
    private const val WIRE_BYTES = 2
    private const val WIRE_FIXED32 = 5
    private val DEFAULT_LAYERS = setOf("place", "poi", "transportation_name")
    private val KEPT_TAGS = setOf("name", "name:es", "class", "subclass", "ref")

    fun parse(data: ByteArray, layers: Set<String> = DEFAULT_LAYERS): List<VectorTileFeature> {
        val result = ArrayList<VectorTileFeature>()
        val reader = PbfReader(data, 0, data.size)
        while (reader.hasRemaining()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            if (field == 3 && wire == WIRE_BYTES) {
                parseLayer(reader.readBytes(), layers, result)
            } else {
                reader.skipField(wire)
            }
        }
        return result
    }

    private fun parseLayer(bytes: ByteArray, wanted: Set<String>, out: MutableList<VectorTileFeature>) {
        val reader = PbfReader(bytes, 0, bytes.size)
        var layerName = ""
        var extent = 4096
        val keys = ArrayList<String>()
        val values = ArrayList<String>()
        val rawFeatures = ArrayList<ByteArray>()
        while (reader.hasRemaining()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 1 && wire == WIRE_BYTES -> layerName = reader.readString()
                field == 2 && wire == WIRE_BYTES -> rawFeatures.add(reader.readBytes())
                field == 3 && wire == WIRE_BYTES -> keys.add(reader.readString())
                field == 4 && wire == WIRE_BYTES -> values.add(parseValue(reader.readBytes()))
                field == 5 && wire == WIRE_VARINT -> {
                    val parsedExtent = reader.readVarint().toInt()
                    if (parsedExtent > 0) extent = parsedExtent
                }
                else -> reader.skipField(wire)
            }
        }
        if (layerName !in wanted) return
        for (featureBytes in rawFeatures) {
            parseFeature(featureBytes, layerName, keys, values, extent)?.let { out.add(it) }
        }
    }

    private fun parseValue(bytes: ByteArray): String {
        val reader = PbfReader(bytes, 0, bytes.size)
        while (reader.hasRemaining()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 1 && wire == WIRE_BYTES -> return reader.readString()
                field == 2 && wire == WIRE_FIXED32 ->
                    return java.lang.Float.intBitsToFloat(reader.readFixed32()).toString()
                field == 3 && wire == WIRE_FIXED64 ->
                    return java.lang.Double.longBitsToDouble(reader.readFixed64()).toString()
                field == 4 && wire == WIRE_VARINT -> return reader.readVarint().toString()
                field == 5 && wire == WIRE_VARINT ->
                    return java.lang.Long.toUnsignedString(reader.readVarint())
                field == 6 && wire == WIRE_VARINT ->
                    return zigzagDecode(reader.readVarint()).toString()
                field == 7 && wire == WIRE_VARINT ->
                    return if (reader.readVarint() != 0L) "true" else "false"
                else -> reader.skipField(wire)
            }
        }
        return ""
    }

    private fun parseFeature(
        bytes: ByteArray,
        layerName: String,
        keys: List<String>,
        values: List<String>,
        extent: Int,
    ): VectorTileFeature? {
        val reader = PbfReader(bytes, 0, bytes.size)
        var geometryType = 0
        var tagIndices: List<Long> = emptyList()
        var geometry: List<Long> = emptyList()
        while (reader.hasRemaining()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 1 && wire == WIRE_VARINT -> reader.readVarint()
                field == 2 && wire == WIRE_BYTES -> tagIndices = readPackedVarints(reader.readBytes())
                field == 2 && wire == WIRE_VARINT -> tagIndices = tagIndices + reader.readVarint()
                field == 3 && wire == WIRE_VARINT -> geometryType = reader.readVarint().toInt()
                field == 4 && wire == WIRE_BYTES -> geometry = readPackedVarints(reader.readBytes())
                else -> reader.skipField(wire)
            }
        }
        if (tagIndices.isEmpty() || geometry.isEmpty()) return null
        val tags = HashMap<String, String>()
        var index = 0
        while (index + 1 < tagIndices.size) {
            val keyIndex = tagIndices[index].toInt()
            val valueIndex = tagIndices[index + 1].toInt()
            index += 2
            if (keyIndex in keys.indices && valueIndex in values.indices) {
                val key = keys[keyIndex]
                if (key in KEPT_TAGS) tags[key] = values[valueIndex]
            }
        }
        if (tags["name"].isNullOrBlank() && tags["name:es"].isNullOrBlank()) return null

        var cursor = 0
        var x = 0L
        var y = 0L
        var sumX = 0.0
        var sumY = 0.0
        var count = 0
        while (cursor < geometry.size) {
            val command = geometry[cursor++].toInt()
            val commandId = command and 0x7
            val repeat = command ushr 3
            when (commandId) {
                1, 2 -> {
                    for (step in 0 until repeat) {
                        if (cursor + 1 >= geometry.size) break
                        x += zigzagDecode(geometry[cursor++])
                        y += zigzagDecode(geometry[cursor++])
                        sumX += x.toDouble()
                        sumY += y.toDouble()
                        count++
                    }
                }
                7 -> Unit
                else -> break
            }
        }
        if (count == 0) return null
        return VectorTileFeature(
            layer = layerName,
            tags = tags,
            geometryType = geometryType,
            pointX = sumX / count,
            pointY = sumY / count,
            extent = extent,
        )
    }

    private fun readPackedVarints(bytes: ByteArray): List<Long> {
        val reader = PbfReader(bytes, 0, bytes.size)
        val result = ArrayList<Long>()
        while (reader.hasRemaining()) result.add(reader.readVarint())
        return result
    }

    private fun zigzagDecode(value: Long): Long = (value ushr 1) xor -(value and 1L)

    /** Latitud geográfica de un píxel dentro de una tesela Web Mercator. */
    fun tileLatitude(z: Int, tileY: Int, pixelY: Double, extent: Int): Double {
        val n = (1 shl z).toDouble()
        val y = tileY + pixelY / extent.coerceAtLeast(1)
        val latitudeRad = atan(sinh(PI * (1.0 - 2.0 * y / n)))
        return Math.toDegrees(latitudeRad)
    }

    /** Longitud geográfica de un píxel dentro de una tesela Web Mercator. */
    fun tileLongitude(z: Int, tileX: Int, pixelX: Double, extent: Int): Double {
        val n = (1 shl z).toDouble()
        val x = tileX + pixelX / extent.coerceAtLeast(1)
        return (x / n) * 360.0 - 180.0
    }

    private class PbfReader(
        private val data: ByteArray,
        private var position: Int,
        private val limit: Int,
    ) {
        fun hasRemaining(): Boolean = position < limit

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (position < limit && shift < 64) {
                val byte = data[position++].toInt() and 0xff
                result = result or ((byte and 0x7f).toLong() shl shift)
                if ((byte and 0x80) == 0) break
                shift += 7
            }
            return result
        }

        fun readBytes(): ByteArray {
            val length = readVarint().toInt()
            if (length < 0 || position + length > limit) {
                position = limit
                return ByteArray(0)
            }
            val result = data.copyOfRange(position, position + length)
            position += length
            return result
        }

        fun readString(): String = readBytes().toString(Charsets.UTF_8)

        fun readFixed32(): Int {
            var result = 0
            for (index in 0 until 4) {
                val byte = if (position < limit) data[position++].toInt() and 0xff else 0
                result = result or (byte shl (8 * index))
            }
            return result
        }

        fun readFixed64(): Long {
            var result = 0L
            for (index in 0 until 8) {
                val byte = if (position < limit) data[position++].toInt() and 0xff else 0
                result = result or (byte.toLong() shl (8 * index))
            }
            return result
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                WIRE_VARINT -> readVarint()
                WIRE_FIXED64 -> position = (position + 8).coerceAtMost(limit)
                WIRE_BYTES -> {
                    val length = readVarint().toInt()
                    position = (position + length.coerceAtLeast(0)).coerceAtMost(limit)
                }
                WIRE_FIXED32 -> position = (position + 4).coerceAtMost(limit)
                else -> position = limit
            }
        }
    }
}
