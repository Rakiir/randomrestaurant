package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PoolsTest {
    private val ud = Category(
        "ud", "UD", "Columbus, OH",
        listOf(Restaurant("Chipotle", cuisine = "Mexican"), Restaurant("Thai 9", cuisine = "thai "), Restaurant("Panera")),
    )
    private val creek = Category(
        "bc", "Beavercreek", "Beavercreek, OH",
        listOf(Restaurant("Sky Asian", cuisine = "Thai"), Restaurant("Taco Bell", cuisine = "Mexican")),
    )
    private val hidden = Category("h", "Hidden", "", listOf(Restaurant("Secret", cuisine = "Sushi")), hidden = true)

    @Test
    fun luckyPoolSkipsHiddenCategories() {
        val names = visibleEntries(listOf(ud, creek, hidden)).map { it.restaurant.name }
        assertEquals(listOf("Chipotle", "Thai 9", "Panera", "Sky Asian", "Taco Bell"), names)
    }

    @Test
    fun cuisinesGroupAcrossCategoriesIgnoringCase() {
        val groups = cuisineGroups(listOf(ud, creek, hidden))
        assertEquals(listOf("Mexican", "thai"), groups.map { it.name })
        assertEquals(listOf("Chipotle", "Taco Bell"), groups[0].entries.map { it.restaurant.name })
        assertEquals(listOf("Thai 9", "Sky Asian"), groups[1].entries.map { it.restaurant.name })
        assertEquals("bc", groups[1].entries[1].category.id)
    }

    @Test
    fun noCuisinesWhenEverythingIsHidden() {
        assertEquals(emptyList<CuisineGroup>(), cuisineGroups(listOf(hidden)))
    }
}
