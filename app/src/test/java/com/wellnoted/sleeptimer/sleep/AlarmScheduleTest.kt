package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmScheduleTest {
    private val zone = ZoneId.of("America/New_York")
    private fun at(m: Int, d: Int, h: Int, min: Int = 0) = ZonedDateTime.of(2026, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()
    private val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

    // 2026-06-12 is a Friday.
    private fun alarm(days: Set<DayOfWeek> = weekdays, h: Int = 7, m: Int = 0) = AlarmEntry(1, h, m, days)

    @Test
    fun everyDayAlarmRingsLaterTodayOrTomorrow() {
        val all = DayOfWeek.entries.toSet()
        assertEquals(at(6, 12, 7), AlarmSchedule.nextTrigger(alarm(all), at(6, 12, 1), zone))
        assertEquals(at(6, 13, 7), AlarmSchedule.nextTrigger(alarm(all), at(6, 12, 8), zone))
        assertEquals(at(6, 13, 7), AlarmSchedule.nextTrigger(alarm(all), at(6, 12, 7), zone)) // exactly now has passed
    }

    @Test
    fun weekdayAlarmSkipsTheWeekend() {
        // Friday evening: next is Monday 15 June.
        assertEquals(at(6, 15, 7), AlarmSchedule.nextTrigger(alarm(), at(6, 12, 20), zone))
        // Friday early: still today.
        assertEquals(at(6, 12, 7), AlarmSchedule.nextTrigger(alarm(), at(6, 12, 5), zone))
    }

    @Test
    fun singleDayAlarmWaitsAWeek() {
        val monday = alarm(setOf(DayOfWeek.MONDAY))
        assertEquals(at(6, 22, 7), AlarmSchedule.nextTrigger(monday, at(6, 15, 8), zone))
    }

    @Test
    fun oneTimeAlarmRingsAtTheNextOccurrence() {
        val once = alarm(emptySet())
        assertEquals(at(6, 12, 7), AlarmSchedule.nextTrigger(once, at(6, 12, 1), zone))
        assertEquals(at(6, 13, 7), AlarmSchedule.nextTrigger(once, at(6, 12, 9), zone))
    }

    @Test
    fun disabledAlarmNeverRings() {
        assertNull(AlarmSchedule.nextTrigger(alarm().copy(enabled = false), at(6, 12, 1), zone))
    }

    @Test
    fun skippingOneOccurrenceOnlyAffectsThatOne() {
        val a = alarm()
        val skipped = AlarmSchedule.skip(a, at(6, 12, 7))
        // Friday 7:00 is skipped, so from early Friday the next is Monday.
        assertEquals(at(6, 15, 7), AlarmSchedule.nextTrigger(skipped, at(6, 12, 1), zone))
        // And afterwards it carries on as normal.
        assertEquals(at(6, 16, 7), AlarmSchedule.nextTrigger(skipped, at(6, 15, 8), zone))
        assertTrue(skipped.enabled)
    }

    @Test
    fun skippingAOneTimeAlarmTurnsItOff() {
        val once = alarm(emptySet())
        val skipped = AlarmSchedule.skip(once, at(6, 12, 7))
        assertFalse(skipped.enabled)
        assertNull(AlarmSchedule.nextTrigger(skipped, at(6, 12, 1), zone))
    }

    @Test
    fun nextAlarmIsTheEarliestOfSeveral() {
        val a = AlarmEntry(1, 7, 0, DayOfWeek.entries.toSet())
        val b = AlarmEntry(2, 6, 30, DayOfWeek.entries.toSet())
        val off = AlarmEntry(3, 5, 0, DayOfWeek.entries.toSet(), enabled = false)
        val (entry, time) = AlarmSchedule.nextAlarm(listOf(a, b, off), at(6, 12, 1), zone)!!
        assertEquals(2L, entry.id)
        assertEquals(at(6, 12, 6, 30), time)
        assertNull(AlarmSchedule.nextAlarm(listOf(off), at(6, 12, 1), zone))
        assertNull(AlarmSchedule.nextAlarm(emptyList(), at(6, 12, 1), zone))
    }

    @Test
    fun upcomingWindowIsTheLastTenMinutes() {
        val t = at(6, 12, 7)
        assertFalse(AlarmSchedule.isUpcoming(t, t - 11 * 60_000L))
        assertTrue(AlarmSchedule.isUpcoming(t, t - 10 * 60_000L))
        assertTrue(AlarmSchedule.isUpcoming(t, t - 1))
        assertFalse(AlarmSchedule.isUpcoming(t, t))
    }

    @Test
    fun staysOnTheLocalClockAcrossDaylightSaving() {
        // Clocks go forward on 8 March 2026.
        val daily = alarm(DayOfWeek.entries.toSet())
        assertEquals(at(3, 8, 7), AlarmSchedule.nextTrigger(daily, at(3, 7, 8), zone))
    }

    @Test
    fun dayMasksRoundTrip() {
        assertEquals(weekdays, AlarmSchedule.maskToDays(AlarmSchedule.daysToMask(weekdays)))
        assertEquals(0, AlarmSchedule.daysToMask(emptySet()))
        assertEquals(127, AlarmSchedule.daysToMask(DayOfWeek.entries.toSet()))
        assertEquals(DayOfWeek.entries.toSet(), AlarmSchedule.maskToDays(127))
    }
}
