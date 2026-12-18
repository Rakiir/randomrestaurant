package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RestaurantPickerTest {
    @Test
    fun singleItemAlwaysReturnsZero() {
        assertEquals(0, pickIndex(1, null))
        assertEquals(0, pickIndex(1, 0))
    }

    @Test
    fun neverRepeatsLastPick() {
        val random = Random(42)
        var last: Int? = null
        repeat(1_000) {
            val pick = pickIndex(5, last, random)
            assertTrue(pick in 0 until 5)
            if (last != null) assertNotEquals(last, pick)
            last = pick
        }
    }

    @Test
    fun everyOtherItemCanBePicked() {
        val random = Random(7)
        val seen = (1..1_000).map { pickIndex(4, 2, random) }.toSet()
        assertEquals(setOf(0, 1, 3), seen)
    }

    @Test
    fun everyDefaultCategoryHasRestaurants() {
        assertTrue(defaultCategories.isNotEmpty())
        defaultCategories.forEach { assertTrue(it.name, it.restaurants.isNotEmpty()) }
    }
}
