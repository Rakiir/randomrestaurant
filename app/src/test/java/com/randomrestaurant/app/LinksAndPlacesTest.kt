package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksAndPlacesTest {
    @Test
    fun directionsUrlEncodesNameAndArea() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=Lily%27s%20Bistro%2C%20Dayton%2C%20OH",
            directionsUrl("Lily's Bistro", "Dayton, OH"),
        )
    }

    @Test
    fun directionsUrlAddsPlaceIdWhenKnown() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=Thai%209%2C%20Dayton&destination_place_id=abc123",
            directionsUrl("Thai 9", "Dayton", "abc123"),
        )
    }

    @Test
    fun menuUrlSearchesGoogle() {
        assertEquals(
            "https://www.google.com/search?q=Ginger%20%26%20Spice%20Dayton%20menu",
            menuUrl("Ginger & Spice", "Dayton"),
        )
    }

    @Test
    fun blankAreaIsLeftOut() {
        assertEquals("Thai 9", searchQuery("Thai 9", "  "))
        assertEquals("https://www.google.com/search?q=Thai%209%20menu", menuUrl("Thai 9", ""))
    }

    @Test
    fun parsesPlaceWithHours() {
        val json = """
            {"places":[{
              "id":"ChIJ123",
              "displayName":{"text":"Thai 9","languageCode":"en"},
              "formattedAddress":"11 Brown St, Dayton, OH 45402, USA",
              "regularOpeningHours":{"weekdayDescriptions":[
                "Monday: 11:00 AM – 9:00 PM","Tuesday: 11:00 AM – 9:00 PM",
                "Wednesday: 11:00 AM – 9:00 PM","Thursday: 11:00 AM – 9:00 PM",
                "Friday: 11:00 AM – 10:00 PM","Saturday: 12:00 – 10:00 PM","Sunday: Closed"]}
            }]}
        """.trimIndent()
        val place = parsePlaceDetails(json)!!
        assertEquals("Thai 9", place.name)
        assertEquals("ChIJ123", place.placeId)
        assertEquals("11 Brown St, Dayton, OH 45402, USA", place.address)
        assertEquals(7, place.weeklyHours.size)
        assertEquals("Sunday: Closed", place.weeklyHours.last())
    }

    @Test
    fun parsesPlaceWithoutHours() {
        val place = parsePlaceDetails("""{"places":[{"id":"x","displayName":{"text":"Pop-up"}}]}""")!!
        assertEquals(emptyList<String>(), place.weeklyHours)
        assertNull(place.address)
    }

    @Test
    fun noMatchIsNull() {
        assertNull(parsePlaceDetails("{}"))
        assertNull(parsePlaceDetails("""{"places":[]}"""))
    }
}
