package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    private val sample = AppData(
        categories = listOf(
            Category(
                "a", "Downtown", "Columbus, OH",
                listOf(Restaurant("Lily's Bistro", cuisine = "Bistro"), Restaurant("McDonald's", "1 High St, Columbus, OH", "ChIJabc", "Fast Food")),
            ),
            Category("b", "Short North", "", emptyList(), hidden = true),
            Category("c", "Dublin", "Dublin, OH", listOf(Restaurant("Tucci's")), buttonColor = 0xFFD32F2F.toInt(), textColor = -1),
        ),
        onlyPickOpen = false,
        openWithinMinutes = 45,
        luckyButtonColor = 0xFF4CAF50.toInt(),
        luckyTextColor = 0xFF000000.toInt(),
        cuisineColors = mapOf("thai" to ButtonStyle(0xFFFF9800.toInt(), null), "mexican" to ButtonStyle(null, -1)),
    )

    @Test
    fun appDataRoundTripsThroughJson() {
        assertEquals(sample, decodeAppData(encodeAppData(sample)))
    }

    @Test
    fun readsTheOlderCategoryListFormat() {
        val old = """[{"id":"ud","name":"UD","searchArea":"Columbus, OH","restaurants":["Chipotle","Thai 9"],"hidden":true,"buttonColor":-16777216}]"""
        val data = decodeAppData(old)
        assertEquals(listOf(Restaurant("Chipotle"), Restaurant("Thai 9")), data.categories.single().restaurants)
        assertTrue(data.categories.single().hidden)
        assertEquals(-16777216, data.categories.single().buttonColor)
        assertTrue(data.onlyPickOpen)
        assertEquals(30, data.openWithinMinutes)
    }

    @Test
    fun addTrimsName() {
        assertEquals(listOf(Restaurant("A"), Restaurant("Taco Bell")), addRestaurant(listOf(Restaurant("A")), Restaurant("  Taco Bell ")))
    }

    @Test
    fun addRejectsBlankAndDuplicates() {
        assertNull(addRestaurant(listOf(Restaurant("Chipotle")), Restaurant("   ")))
        assertNull(addRestaurant(listOf(Restaurant("Chipotle")), Restaurant("chipotle")))
        val mcd = Restaurant("McDonald's", "1 High St", "p1")
        assertNull(addRestaurant(listOf(mcd), mcd.copy()))
    }

    @Test
    fun sameNameAtDifferentPlacesIsAllowed() {
        val list = listOf(Restaurant("McDonald's", "1 High St", "p1"))
        assertEquals(2, addRestaurant(list, Restaurant("McDonald's", "9 Broad St", "p2"))?.size)
    }

    @Test
    fun categoryNamesMustBeUnique() {
        val categories = listOf(Category("a", "UD", "", emptyList()))
        assertTrue(isCategoryNameAvailable(categories, "Short North"))
        assertFalse(isCategoryNameAvailable(categories, " ud "))
        assertFalse(isCategoryNameAvailable(categories, "  "))
        assertTrue(isCategoryNameAvailable(categories, "UD", exceptId = "a"))
    }

    @Test
    fun moveReordersAndIgnoresOutOfRange() {
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").move(1, -1))
        assertEquals(listOf("a", "c", "b"), listOf("a", "b", "c").move(1, 1))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").move(0, -1))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").move(2, 1))
    }

    @Test
    fun googleTypeBecomesCuisine() {
        assertEquals("Mexican", cuisineFromGoogleType("Mexican Restaurant"))
        assertEquals("Pizza", cuisineFromGoogleType("Pizza restaurant"))
        assertEquals("Cafe", cuisineFromGoogleType("Cafe"))
        assertNull(cuisineFromGoogleType("Restaurant"))
        assertNull(cuisineFromGoogleType(null))
    }

    @Test
    fun thereAreAtLeastThreeShadesOfEachColorFamily() {
        // 10 families x 3 shades, plus neutrals.
        assertTrue(colorChoices.size >= 30)
        assertEquals(colorChoices.size, colorChoices.toSet().size)
    }

    @Test
    fun defaultButtonIsDeepPurpleWithWhiteText() {
        assertEquals(0xFF4A148C.toInt(), DEFAULT_BUTTON_COLOR)
        assertEquals(0xFFFFFFFF.toInt(), DEFAULT_TEXT_COLOR)
    }

    @Test
    fun paletteHasRoyalPurpleAndLavenderButNotTheOldFirstColor() {
        assertTrue(0xFF7851A9.toInt() in colorChoices)
        assertTrue(0xFFB57EDC.toInt() in colorChoices)
        assertFalse(0xFFEF9A9A.toInt() in colorChoices)
    }
}
