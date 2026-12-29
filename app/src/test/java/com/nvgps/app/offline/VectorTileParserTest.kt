package com.nvgps.app.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class VectorTileParserTest {
    private fun varint(value: Long): ByteArray {
        val out = ByteArrayOutputStream()
        var remaining = value
        while (true) {
            if (remaining and 0x7fL.inv() == 0L) {
                out.write(remaining.toInt())
                break
            }
            out.write(((remaining and 0x7fL) or 0x80L).toInt())
            remaining = remaining ushr 7
        }
        return out.toByteArray()
    }

    private fun fieldVarint(field: Int, value: Long): ByteArray =
        varint(((field shl 3) or 0).toLong()) + varint(value)

    private fun fieldBytes(field: Int, bytes: ByteArray): ByteArray =
        varint(((field shl 3) or 2).toLong()) + varint(bytes.size.toLong()) + bytes

    private fun fieldString(field: Int, text: String): ByteArray =
        fieldBytes(field, text.toByteArray(Charsets.UTF_8))

    private fun packed(values: List<Long>): ByteArray {
        val out = ByteArrayOutputStream()
        values.forEach { out.write(varint(it)) }
        return out.toByteArray()
    }

    private fun zigzag(value: Int): Long =
        ((value shl 1) xor (value shr 31)).toLong()

    private fun pointFeature(name: String, x: Int, y: Int): ByteArray {
        // Claves: 0 = name; valores: 0 = name.
        val tags = fieldBytes(2, packed(listOf(0L, 0L)))
        val type = fieldVarint(3, 1L)
        val geometry = fieldBytes(
            4,
            packed(
                listOf(
                    9L, // MoveTo, 1 punto
                    zigzag(x),
                    zigzag(y),
                ),
            ),
        )
        return tags + type + geometry
    }

    private fun layer(name: String, features: List<ByteArray>, names: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(fieldString(1, name))
        features.forEach { out.write(fieldBytes(2, it)) }
        out.write(fieldString(3, "name"))
        out.write(fieldString(3, "class"))
        names.forEach { out.write(fieldBytes(4, fieldString(1, it))) }
        out.write(fieldVarint(5, 4096L))
        return out.toByteArray()
    }

    @Test
    fun parsesPointFeatureWithNameAndCoordinates() {
        val feature = pointFeature("Café Central", 2048, 2048)
        val layer = layer("poi", listOf(feature), listOf("Café Central"))
        val tile = fieldBytes(3, layer)

        val features = VectorTileParser.parse(tile)
        assertEquals(1, features.size)
        val parsed = features.single()
        assertEquals("poi", parsed.layer)
        assertEquals("Café Central", parsed.tags["name"])
        assertEquals(1, parsed.geometryType)
        assertEquals(2048.0, parsed.pointX, 0.01)
        assertEquals(2048.0, parsed.pointY, 0.01)
        assertEquals(4096, parsed.extent)

        val latitude = VectorTileParser.tileLatitude(0, 0, parsed.pointY, parsed.extent)
        val longitude = VectorTileParser.tileLongitude(0, 0, parsed.pointX, parsed.extent)
        assertEquals(0.0, latitude, 0.0001)
        assertEquals(0.0, longitude, 0.0001)
    }

    @Test
    fun ignoresUnknownLayersAndUnnamedFeatures() {
        val placeFeature = pointFeature("Graz", 2048, 2048)
        val placeLayer = layer("place", listOf(placeFeature), listOf("Graz"))
        val unnamedFeature = fieldVarint(3, 1L) +
            fieldBytes(4, packed(listOf(9L, zigzag(100), zigzag(100))))
        val poiLayer = ByteArrayOutputStream().apply {
            write(fieldString(1, "poi"))
            write(fieldBytes(2, unnamedFeature))
            write(fieldString(3, "name"))
            write(fieldBytes(4, fieldString(1, "Sin nombre")))
            write(fieldVarint(5, 4096L))
        }.toByteArray()
        val waterLayer = layer("water", listOf(placeFeature), listOf("Agua"))

        val tile = fieldBytes(3, placeLayer) + fieldBytes(3, poiLayer) + fieldBytes(3, waterLayer)
        val features = VectorTileParser.parse(tile)
        assertEquals(1, features.size)
        assertEquals("place", features.single().layer)
        assertEquals("Graz", features.single().tags["name"])
    }

    @Test
    fun convertsTilePixelsToGeographicCoordinates() {
        // Esquina noroeste del mundo en el zoom 0.
        assertEquals(85.0511, VectorTileParser.tileLatitude(0, 0, 0.0, 4096), 0.001)
        assertEquals(-180.0, VectorTileParser.tileLongitude(0, 0, 0.0, 4096), 0.001)
        // Esquina sureste.
        assertEquals(-85.0511, VectorTileParser.tileLatitude(0, 0, 4096.0, 4096), 0.001)
        assertEquals(180.0, VectorTileParser.tileLongitude(0, 0, 4096.0, 4096), 0.001)
    }

    @Test
    fun formatsOfflinePlaceLabelsInSpanish() {
        assertEquals("Supermercado", OfflineTileIndex.categoryLabel(mapOf("shop" to "supermarket")))
        assertEquals("Farmacia", OfflineTileIndex.categoryLabel(mapOf("amenity" to "pharmacy")))
        assertEquals("Ciudad", OfflineTileIndex.categoryLabel(mapOf("place" to "city")))
        assertEquals("Parada", OfflineTileIndex.categoryLabel(mapOf("public_transport" to "bus_stop")))
        assertEquals("Calle", OfflineTileIndex.categoryLabel(mapOf("highway" to "residential")))
        assertEquals(
            "Farmacia · Graz",
            OfflineTileIndex.buildDisplayName("Farmacia Central", mapOf("amenity" to "pharmacy"), "Graz"),
        )
        assertTrue(OfflineTileIndex.buildDisplayName("Central", mapOf("amenity" to "restaurant"), "Graz")
            .startsWith("Restaurante"))
    }
}
