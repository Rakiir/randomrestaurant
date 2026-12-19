package com.randomrestaurant.app

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

const val MINUTES_PER_WEEK = 7 * 24 * 60

/**
 * One opening period from Google, as minutes since Sunday 00:00 in the restaurant's
 * local time. [close] is null for places open 24 hours.
 */
data class OpenPeriod(val open: Int, val close: Int?)

/** Minutes since Sunday 00:00 for a Google day (0 = Sunday), hour and minute. */
fun minuteOfWeek(day: Int, hour: Int, minute: Int): Int = day * 24 * 60 + hour * 60 + minute

/** Minutes since Sunday 00:00 right now, in the place's time zone (UTC offset in minutes). */
fun nowMinuteOfWeek(utcOffsetMinutes: Int?, now: Instant = Instant.now()): Int {
    val zone = utcOffsetMinutes?.let { ZoneOffset.ofTotalSeconds(it * 60) } ?: ZoneId.systemDefault()
    val time = ZonedDateTime.ofInstant(now, zone)
    val day = time.dayOfWeek.value % 7 // Java: Monday = 1 ... Sunday = 7; Google: Sunday = 0.
    return minuteOfWeek(day, time.hour, time.minute)
}

/**
 * True if the place is open at [now] (minutes since Sunday 00:00) or opens within
 * [withinMinutes] after it. Handles periods that run past midnight or past Saturday night.
 */
fun isOpenWithin(periods: List<OpenPeriod>, now: Int, withinMinutes: Int): Boolean =
    periods.any { period ->
        val close = period.close ?: return@any true
        val end = if (close <= period.open) close + MINUTES_PER_WEEK else close
        listOf(-MINUTES_PER_WEEK, 0, MINUTES_PER_WEEK).any { shift ->
            val start = period.open + shift
            val stop = end + shift
            start <= now + withinMinutes && stop > now
        }
    }
