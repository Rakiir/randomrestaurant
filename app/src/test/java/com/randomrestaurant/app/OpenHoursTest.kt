package com.randomrestaurant.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

class OpenHoursTest {
    // Monday 11:00 to 21:00.
    private val monday = listOf(OpenPeriod(minuteOfWeek(1, 11, 0), minuteOfWeek(1, 21, 0)))

    @Test
    fun openDuringHours() {
        assertTrue(isOpenWithin(monday, minuteOfWeek(1, 12, 0), 0))
    }

    @Test
    fun closedAtClosingTime() {
        assertFalse(isOpenWithin(monday, minuteOfWeek(1, 21, 0), 30))
    }

    @Test
    fun opensSoonCountsWithinWindow() {
        val now = minuteOfWeek(1, 10, 40)
        assertTrue(isOpenWithin(monday, now, 30))
        assertFalse(isOpenWithin(monday, now, 15))
    }

    @Test
    fun lateNightPeriodPastMidnight() {
        // Friday 18:00 to Saturday 02:00.
        val friday = listOf(OpenPeriod(minuteOfWeek(5, 18, 0), minuteOfWeek(6, 2, 0)))
        assertTrue(isOpenWithin(friday, minuteOfWeek(6, 1, 0), 0))
        assertFalse(isOpenWithin(friday, minuteOfWeek(6, 3, 0), 0))
    }

    @Test
    fun saturdayNightIntoSunday() {
        // Saturday 20:00 to Sunday 01:00 wraps around the end of the week.
        val saturday = listOf(OpenPeriod(minuteOfWeek(6, 20, 0), minuteOfWeek(0, 1, 0)))
        assertTrue(isOpenWithin(saturday, minuteOfWeek(0, 0, 30), 0))
        assertTrue(isOpenWithin(saturday, minuteOfWeek(6, 23, 0), 0))
        assertFalse(isOpenWithin(saturday, minuteOfWeek(0, 2, 0), 0))
    }

    @Test
    fun opensSoonAcrossTheWeekBoundary() {
        // Opens Sunday 00:10; it's Saturday 23:50.
        val sunday = listOf(OpenPeriod(minuteOfWeek(0, 0, 10), minuteOfWeek(0, 12, 0)))
        assertTrue(isOpenWithin(sunday, minuteOfWeek(6, 23, 50), 30))
    }

    @Test
    fun openAllDayHasNoClose() {
        assertTrue(isOpenWithin(listOf(OpenPeriod(0, null)), minuteOfWeek(3, 4, 0), 0))
    }

    @Test
    fun noPeriodsMeansClosed() {
        assertFalse(isOpenWithin(emptyList(), minuteOfWeek(3, 12, 0), 30))
    }

    @Test
    fun nowUsesThePlacesOffset() {
        // 2026-12-21 is a Monday; 17:00 UTC is 12:00 in Columbus (UTC-5).
        val instant = Instant.parse("2026-12-21T17:00:00Z")
        assertEquals(minuteOfWeek(1, 12, 0), nowMinuteOfWeek(-300, instant))
        // Sunday 02:00 UTC is still Saturday 21:00 at UTC-5.
        assertEquals(minuteOfWeek(6, 21, 0), nowMinuteOfWeek(-300, Instant.parse("2026-12-20T02:00:00Z")))
    }

    @Test
    fun pickOrderPutsLastPickLast() {
        repeat(50) { seed ->
            val order = pickOrder(5, 2, Random(seed))
            assertEquals(setOf(0, 1, 2, 3, 4), order.toSet())
            assertEquals(2, order.last())
        }
    }

    @Test
    fun parsesPeriodsFromGoogle() {
        val json = """
            {"places":[{"id":"p","displayName":{"text":"Diner"},"utcOffsetMinutes":-300,
              "regularOpeningHours":{"periods":[
                {"open":{"day":1,"hour":11,"minute":0},"close":{"day":1,"hour":21,"minute":30}},
                {"open":{"day":0,"hour":0,"minute":0}}
              ]}}]}
        """.trimIndent()
        val place = parsePlaceSearch(json).single()
        assertEquals(-300, place.utcOffsetMinutes)
        assertEquals(
            listOf(OpenPeriod(minuteOfWeek(1, 11, 0), minuteOfWeek(1, 21, 30)), OpenPeriod(0, null)),
            place.periods,
        )
    }
}
