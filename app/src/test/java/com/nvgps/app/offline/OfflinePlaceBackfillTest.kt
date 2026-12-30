package com.nvgps.app.offline

import org.junit.Assert.assertEquals
import org.junit.Test

class OfflinePlaceBackfillTest {
    private val place = OfflinePlace("Café Central", "Cafetería · Graz", 47.07, 15.44)

    @Test
    fun backfillsOnlyZonesWithoutPlaceRecord() {
        val legacy = zone("legacy")
        val current = zone("current")
        val saved = mutableListOf<Pair<String, List<OfflinePlace>>>()
        val finished = mutableListOf<Pair<String, OfflineBackfillStatus>>()

        val updated = OfflinePlaceBackfill.sync(
            zones = listOf(legacy, current),
            hasPlaceRecord = { it == "current" },
            build = { zone ->
                assertEquals("legacy", zone.id)
                listOf(place)
            },
            save = { zone, places -> saved.add(zone.id to places) },
            onZoneFinished = { zone, status -> finished.add(zone.id to status) },
        )

        assertEquals(listOf("legacy"), updated)
        assertEquals(listOf("legacy" to listOf(place)), saved)
        assertEquals(listOf("legacy" to OfflineBackfillStatus.UPDATED), finished)
    }

    @Test
    fun savesEmptyIndexesAndReportsFailedBuildsPending() {
        val empty = zone("empty")
        val failing = zone("failing")
        val saved = mutableListOf<Pair<String, List<OfflinePlace>>>()
        val finished = mutableListOf<Pair<String, OfflineBackfillStatus>>()

        val updated = OfflinePlaceBackfill.sync(
            zones = listOf(empty, failing),
            hasPlaceRecord = { false },
            build = { zone ->
                if (zone.id == "empty") emptyList() else error("fallo")
            },
            save = { zone, places -> saved.add(zone.id to places) },
            onZoneFinished = { zone, status -> finished.add(zone.id to status) },
        )

        assertEquals(listOf("empty"), updated)
        assertEquals(listOf("empty" to emptyList<OfflinePlace>()), saved)
        assertEquals(
            listOf(
                "empty" to OfflineBackfillStatus.UPDATED,
                "failing" to OfflineBackfillStatus.PENDING,
            ),
            finished,
        )
    }

    private fun zone(id: String): OfflineZone = OfflineZone(
        id = id,
        name = "Zona $id",
        centerLat = 47.07,
        centerLon = 15.44,
        radiusKm = 5.0,
        createdAt = 0L,
        sizeBytes = 0L,
        tileCount = 0,
        tiles = emptyList(),
    )
}
