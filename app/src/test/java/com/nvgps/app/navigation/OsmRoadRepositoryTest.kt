package com.nvgps.app.navigation

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class OsmRoadRepositoryTest {
    private val queryCount = AtomicInteger(0)

    private val parsedResponse = OsmRoadResponse(
        ways = listOf(
            OsmWay(
                id = 101L,
                tags = mapOf("highway" to "residential", "maxspeed" to "30", "turn:lanes" to "left|right"),
                nodes = listOf(LatLng(40.0251, -3.6749), LatLng(40.0252, -3.6748)),
            ),
        ),
    )

    private fun route(): RouteResult = RouteResult(
        geometry = listOf(LatLng(40.0251, -3.6749), LatLng(40.0252, -3.6748)),
        steps = emptyList(),
        distanceMeters = 20.0,
        durationSeconds = 2.0,
    )

    @Before
    fun setUp() {
        OsmRoadRepository.clearCache()
        queryCount.set(0)
        OsmRoadRepository.queryRunner = { _, _, _ ->
            queryCount.incrementAndGet()
            "{}"
        }
        OsmRoadRepository.responseParser = { parsedResponse }
    }

    @After
    fun tearDown() {
        OsmRoadRepository.clearCache()
        OsmRoadRepository.queryRunner = { query, budgetMs, readTimeoutMs ->
            OsmOverpass.query(query, budgetMs, readTimeoutMs)
        }
        OsmRoadRepository.responseParser = { body -> OsmRoadData.parseResponse(body) }
    }

    @Test
    fun cachesLimitsByZoneAndSharesCellsBetweenRouteAndMap() {
        val first = OsmRoadRepository.loadRouteLimits(route())
        assertTrue(first.success)
        assertEquals(1, queryCount.get())
        assertEquals(1, first.response.ways.size)

        val second = OsmRoadRepository.loadRouteLimits(route())
        assertTrue(second.success)
        assertEquals(1, queryCount.get())
        assertEquals(1, second.response.ways.size)

        val map = OsmRoadRepository.loadMapAround(40.025, -3.675, 0.015)
        assertNotNull(map)
        assertEquals(1, map!!.ways.size)
        // Límites sale de caché; solo se consulta la capa pesada de esa celda.
        assertEquals(2, queryCount.get())
    }

    @Test
    fun deduplicatesConcurrentQueriesForTheSameCell() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        OsmRoadRepository.queryRunner = { _, _, _ ->
            queryCount.incrementAndGet()
            started.countDown()
            release.await(2, TimeUnit.SECONDS)
            "{}"
        }
        val executor = Executors.newFixedThreadPool(2)
        try {
            val first = executor.submit<OsmLayerResult> {
                OsmRoadRepository.loadRouteLimits(route())
            }
            assertTrue(started.await(2, TimeUnit.SECONDS))
            val second = executor.submit<OsmLayerResult> {
                OsmRoadRepository.loadRouteLimits(route())
            }
            Thread.sleep(150)
            release.countDown()
            assertTrue(first.get(3, TimeUnit.SECONDS).success)
            assertTrue(second.get(3, TimeUnit.SECONDS).success)
            assertEquals(1, queryCount.get())
        } finally {
            executor.shutdownNow()
        }
    }
}
