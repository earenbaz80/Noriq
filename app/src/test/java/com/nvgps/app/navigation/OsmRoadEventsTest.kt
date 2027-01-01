package com.nvgps.app.navigation

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class OsmRoadEventsTest {
    private val queryCount = AtomicInteger(0)

    private val sampleResponse = """
        {"elements":[
          {"type":"way","id":1,"center":{"lat":47.07,"lon":15.44},"tags":{"highway":"construction","construction":"residential","name":"Raubergasse","opening_date":"2027-05","access":"no"}},
          {"type":"way","id":2,"center":{"lat":47.08,"lon":15.45},"tags":{"highway":"residential","construction":"residential","name":"Schörgelgasse"}},
          {"type":"way","id":3,"center":{"lat":47.09,"lon":15.46},"tags":{"highway":"residential","construction":"no","name":"Thaddäus-Stammel-Straße"}},
          {"type":"way","id":4,"center":{"lat":47.10,"lon":15.47},"tags":{"building":"construction","construction":"apartments"}},
          {"type":"way","id":1,"center":{"lat":47.07,"lon":15.44},"tags":{"highway":"construction","name":"Duplicado"}}
        ]}
    """.trimIndent()

    @Before
    fun setUp() {
        OsmRoadEvents.clearCache()
        queryCount.set(0)
        OsmRoadEvents.queryRunner = { _, _, _ ->
            queryCount.incrementAndGet()
            sampleResponse
        }
    }

    @After
    fun tearDown() {
        OsmRoadEvents.clearCache()
        OsmRoadEvents.queryRunner = { query, budgetMs, readTimeoutMs ->
            OsmOverpass.query(query, budgetMs, readTimeoutMs)
        }
    }

    @Test
    fun parsesRoadworksAndClosuresAndIgnoresOtherConstruction() {
        val events = OsmRoadEvents.parse(sampleResponse)
        assertEquals(2, events.size)

        val closure = events[0]
        assertEquals(1L, closure.id)
        assertEquals("closure", closure.kind)
        assertEquals("Raubergasse", closure.name)
        assertEquals("2027-05", closure.openingDate)
        assertEquals(47.07, closure.latitude, 0.0001)
        assertEquals(15.44, closure.longitude, 0.0001)

        val works = events[1]
        assertEquals(2L, works.id)
        assertEquals("works", works.kind)
        assertEquals("Schörgelgasse", works.name)
    }

    @Test
    fun cachesEventsByCellAndAvoidsRepeatedQueries() {
        val first = OsmRoadEvents.loadAround(47.07, 15.44, 0.005)
        assertEquals(2, first.size)
        assertEquals(1, queryCount.get())

        val second = OsmRoadEvents.loadAround(47.07, 15.44, 0.005)
        assertEquals(2, second.size)
        assertEquals(1, queryCount.get())

        val far = OsmRoadEvents.loadAround(47.17, 15.54, 0.005)
        assertEquals(2, far.size)
        assertTrue(queryCount.get() > 1)
    }

    @Test
    fun queryAsksOnlyForRoadworksAndClosuresInBoundingBox() {
        val query = OsmRoadEvents.buildQuery(47.0, 15.3, 47.2, 15.6)
        assertTrue(query.contains("47.0,15.3,47.2,15.6"))
        assertTrue(query.contains("highway\"=\"construction"))
        assertTrue(query.contains("construction"))
        assertTrue(query.contains("out tags center"))
    }
}
