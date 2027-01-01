package com.nvgps.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmPlacesAlongRouteTest {
    private fun route(): RouteResult = RouteResult(
        geometry = listOf(LatLng(47.000, 15.000), LatLng(47.010, 15.000)),
        steps = emptyList(),
        distanceMeters = 1112.0,
        durationSeconds = 100.0,
    )

    @Test
    fun buildsQueryWithEnabledCategoriesAndBounds() {
        val query = placesOverpassQuery(route(), setOf("food", "fuel"))
        assertNotNull(query)
        query!!
        assertTrue(query.contains("amenity"))
        assertTrue(query.contains("restaurant"))
        assertTrue(query.contains("fuel"))
        assertFalse(query.contains("shop"))
        assertTrue(query.contains("46.9800,14.9800,47.0300,15.0200"))
        assertTrue(query.contains("out tags center"))

        assertNull(placesOverpassQuery(route(), emptySet()))
        assertNull(placesOverpassQuery(route().copy(geometry = listOf(LatLng(47.0, 15.0))), setOf("food")))
    }

    @Test
    fun parsesNodesAndWaysWithCenterAndSkipsUnnamed() {
        val body = """
            {"elements":[
              {"type":"node","id":1,"lat":47.001,"lon":15.001,"tags":{"amenity":"restaurant","name":"Café Graz"}},
              {"type":"way","id":2,"center":{"lat":47.002,"lon":15.002},"tags":{"shop":"bakery","name":"Panadería"}},
              {"type":"node","id":3,"lat":47.003,"lon":15.003,"tags":{"amenity":"fuel"}},
              {"type":"node","id":4,"lat":47.004,"lon":15.004,"tags":{"amenity":"fuel","name":"Gasolinera"}},
              {"type":"node","id":5,"lat":47.005,"lon":15.005,"tags":{"amenity":"pharmacy","name":"Farmacia"}}
            ]}
        """.trimIndent()
        val places = parsePlaces(body, setOf("food", "shopping", "fuel"))
        assertEquals(3, places.size)
        val food = places.first { it.id == 1L }
        assertEquals("Café Graz", food.name)
        assertEquals("food", food.category)
        assertEquals(47.001, food.latitude, 0.0)
        val shopping = places.first { it.id == 2L }
        assertEquals("shopping", shopping.category)
        assertEquals(47.002, shopping.latitude, 0.0)
        assertEquals("fuel", places.first { it.id == 4L }.category)
        // La farmacia no está en las categorías pedidas.
        assertFalse(places.any { it.id == 5L })
        assertTrue(parsePlaces("no json", setOf("food")).isEmpty())
        assertTrue(parsePlaces(body, emptySet()).isEmpty())
    }

    @Test
    fun matchesPlacesToRouteFilteringDistanceAndOrdering() {
        val places = listOf(
            RoutePlace(1, "Lejos", "food", 47.005, 15.020, 0.0, 0.0),
            RoutePlace(2, "Cerca al final", "fuel", 47.009, 15.001, 0.0, 0.0),
            RoutePlace(3, "Cerca al inicio", "food", 47.001, 15.001, 0.0, 0.0),
        )
        val matched = matchPlacesToRoute(places, route())
        assertEquals(listOf(3L, 2L), matched.map { it.id })
        val first = matched.first()
        assertTrue(first.routeProgressMeters < 200.0)
        assertTrue(first.distanceFromRouteMeters < 150.0)
        val last = matched.last()
        assertTrue(last.routeProgressMeters > 900.0)
        // Con distancia máxima muy pequeña, solo quedan los que están sobre la línea.
        val strict = matchPlacesToRoute(places, route(), maxDistanceMeters = 1.0)
        assertTrue(strict.isEmpty())
        assertEquals(1, matchPlacesToRoute(places, route(), maxPlaces = 1).size)
        assertTrue(matchPlacesToRoute(places, route().copy(geometry = emptyList())).isEmpty())
    }
}
