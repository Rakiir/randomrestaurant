package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestaurantStoreTest {
    @Test
    fun listRoundTripsThroughJson() {
        val list = listOf("Lily's Bistro", "Ginger & Spice", "What \"the\" Pho")
        assertEquals(list, decodeList(encodeList(list)))
    }

    @Test
    fun addTrimsName() {
        assertEquals(listOf("A", "Taco Bell"), addRestaurant(listOf("A"), "  Taco Bell "))
    }

    @Test
    fun addRejectsBlankAndDuplicates() {
        assertNull(addRestaurant(listOf("Chipotle"), "   "))
        assertNull(addRestaurant(listOf("Chipotle"), "chipotle"))
    }
}
