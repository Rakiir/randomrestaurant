package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoriesTest {
    @Test
    fun categoriesRoundTripThroughJson() {
        val categories = listOf(
            Category("a", "Downtown", "Columbus, OH", listOf("Lily's Bistro", "What \"the\" Pho")),
            Category("b", "Short North", "", emptyList(), hidden = true),
            Category("c", "Dublin", "Dublin, OH", listOf("Tucci's"), buttonColor = 0xFFD32F2F.toInt(), textColor = 0xFFFFFFFF.toInt()),
        )
        assertEquals(categories, decodeCategories(encodeCategories(categories)))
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

    @Test
    fun categoryNamesMustBeUnique() {
        val categories = listOf(Category("a", "UD", "", emptyList()))
        assertTrue(isCategoryNameAvailable(categories, "Short North"))
        assertFalse(isCategoryNameAvailable(categories, " ud "))
        assertFalse(isCategoryNameAvailable(categories, "  "))
        // Renaming a category to its own name is fine.
        assertTrue(isCategoryNameAvailable(categories, "UD", exceptId = "a"))
    }
}
