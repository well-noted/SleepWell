package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WakeAlarmMathTest {
    private val zone = ZoneId.of("America/New_York")

    private fun at(y: Int, mo: Int, d: Int, hh: Int, mm: Int = 0): Long =
        ZonedDateTime.of(y, mo, d, hh, mm, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun laterTodayStaysToday() {
        assertEquals(at(2026, 6, 10, 7), WakeAlarmMath.nextTrigger(at(2026, 6, 10, 1), 7, 0, zone))
    }

    @Test
    fun alreadyPassedRollsToTomorrow() {
        assertEquals(at(2026, 6, 11, 7), WakeAlarmMath.nextTrigger(at(2026, 6, 10, 8), 7, 0, zone))
    }

    @Test
    fun exactlyNowRollsToTomorrow() {
        assertEquals(at(2026, 6, 11, 7), WakeAlarmMath.nextTrigger(at(2026, 6, 10, 7), 7, 0, zone))
    }

    @Test
    fun staysOnTheLocalClockAcrossDaylightSaving() {
        // Clocks go forward on 8 March 2026; 07:00 the next day is still 07:00 local, 22 h later.
        val trigger = WakeAlarmMath.nextTrigger(at(2026, 3, 7, 8), 7, 0, zone)
        assertEquals(at(2026, 3, 8, 7), trigger)
        assertEquals(22 * 60 * 60_000L, trigger - at(2026, 3, 7, 8))
    }

    @Test
    fun snoozeIsTenMinutesOut() {
        assertEquals(1_000L + 10 * 60_000L, WakeAlarmMath.snoozeTrigger(1_000L))
    }
}
