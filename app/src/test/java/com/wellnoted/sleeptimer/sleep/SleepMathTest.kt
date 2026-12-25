package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SleepMathTest {
    private val zone = ZoneId.of("America/New_York")
    private val h = 60 * 60_000L

    private fun at(y: Int, mo: Int, d: Int, hh: Int, mm: Int = 0): Long =
        ZonedDateTime.of(y, mo, d, hh, mm, 0, 0, zone).toInstant().toEpochMilli()

    /** 23:00 on [day] to 07:00 the next morning. */
    private fun night(day: Int, pickups: List<Long> = emptyList()) =
        SleepSession(at(2026, 3, day, 23), at(2026, 3, day + 1, 7), WakeSource.ALARM, 30, pickups)

    private val now = at(2026, 3, 20, 12)

    @Test
    fun openSessionDurationRunsToNow() {
        val s = SleepSession(startedAt = now - 2 * h)
        assertTrue(s.isOpen)
        assertEquals(2 * h, s.durationMs(now))
    }

    @Test
    fun sessionCountsTowardsTheDayYouWokeUp() {
        assertEquals(LocalDate.of(2026, 3, 2), SleepMath.dayOf(night(1), now, zone))
    }

    @Test
    fun pickupsCloseTogetherAreOne() {
        val s = SleepSession(startedAt = 1_000_000, pickups = listOf(2_000_000))
        assertFalse(SleepMath.shouldRecordPickup(s, 2_000_000 + SleepMath.PICKUP_DEBOUNCE_MS - 1))
        assertTrue(SleepMath.shouldRecordPickup(s, 2_000_000 + SleepMath.PICKUP_DEBOUNCE_MS))
        assertTrue(SleepMath.shouldRecordPickup(s.copy(pickups = emptyList()), 1_500_000))
        assertFalse(SleepMath.shouldRecordPickup(s, 1_000_000))
    }

    @Test
    fun dailySeriesFillsGapsAndSumsNaps() {
        val nap = SleepSession(at(2026, 3, 3, 14), at(2026, 3, 3, 15), WakeSource.MANUAL)
        val series = SleepMath.dailySeries(listOf(night(1), nap), LocalDate.of(2026, 3, 4), 4, now, zone)
        assertEquals(4, series.size)
        assertEquals(LocalDate.of(2026, 3, 1), series.first().date)
        assertEquals(0L, series[0].totalMs)
        assertEquals(8 * h, series[1].totalMs) // woke 2 March
        assertEquals(1 * h, series[2].totalMs) // nap on 3 March
        assertEquals(0L, series[3].totalMs)
    }

    @Test
    fun accidentalShortSessionsAreIgnored() {
        val blip = SleepSession(at(2026, 3, 2, 1), at(2026, 3, 2, 1, 2), WakeSource.MANUAL)
        val series = SleepMath.dailySeries(listOf(blip), LocalDate.of(2026, 3, 2), 1, now, zone)
        assertEquals(0L, series.single().totalMs)
        assertEquals(0, SleepMath.summarize(listOf(blip), LocalDate.of(2026, 3, 2), 7, now, zone).nights)
    }

    @Test
    fun summaryAveragesDurationAndPickups() {
        val sessions = listOf(
            night(1, pickups = listOf(at(2026, 3, 2, 3))),
            SleepSession(at(2026, 3, 2, 23), at(2026, 3, 3, 5), WakeSource.MANUAL), // 6 h
        )
        val s = SleepMath.summarize(sessions, LocalDate.of(2026, 3, 3), 7, now, zone)
        assertEquals(2, s.nights)
        assertEquals(7 * h, s.averageMs)
        assertEquals(8 * h, s.longestMs)
        assertEquals(6 * h, s.shortestMs)
        assertEquals(0.5, s.averagePickups, 1e-9)
        assertEquals(23 * 60, s.averageStartMinuteOfDay)
    }

    @Test
    fun summaryOfNothingIsEmpty() {
        val s = SleepMath.summarize(emptyList(), LocalDate.of(2026, 3, 3), 7, now, zone)
        assertEquals(0, s.nights)
        assertNull(s.averageStartMinuteOfDay)
        assertNull(s.startSpreadMinutes)
    }

    @Test
    fun openSessionsAreExcludedFromSummary() {
        val s = SleepMath.summarize(listOf(SleepSession(now - 3 * h)), LocalDate.of(2026, 3, 20), 7, now, zone)
        assertEquals(0, s.nights)
    }

    @Test
    fun averageBedtimeAcrossMidnightIsMidnightNotNoon() {
        assertEquals(0, SleepMath.circularMeanMinutes(listOf(23 * 60 + 30, 30)))
    }

    @Test
    fun spreadIsSmallForRegularBedtimesAndLargeOtherwise() {
        val regular = SleepMath.circularSpreadMinutes(listOf(23 * 60, 23 * 60 + 5, 22 * 60 + 55))!!
        val erratic = SleepMath.circularSpreadMinutes(listOf(21 * 60, 2 * 60, 23 * 60))!!
        assertTrue(regular < 10)
        assertTrue(erratic > regular * 5)
    }

    @Test
    fun csvHasOneRowPerCompletedSessionOldestFirst() {
        val open = SleepSession(now - h)
        val csv = SleepMath.toCsv(listOf(night(5), open, night(1)), now, zone).lines().filter { it.isNotEmpty() }
        assertEquals(SleepMath.CSV_HEADER, csv[0])
        assertEquals(3, csv.size)
        assertEquals("2026-03-02,2026-03-01T23:00-05:00,2026-03-02T07:00-05:00,480,0,0,alarm,30", csv[1])
        assertTrue(csv[2].startsWith("2026-03-06"))
    }

    @Test
    fun csvHandlesMissingOptionalFields() {
        val s = SleepSession(at(2026, 3, 1, 23), at(2026, 3, 2, 7))
        val row = SleepMath.toCsv(listOf(s), now, zone).lines()[1]
        assertTrue(row.endsWith("480,0,0,,"))
    }

    @Test
    fun jsonIncludesPickupTimes() {
        val json = SleepMath.toJson(listOf(night(1, listOf(at(2026, 3, 2, 3)))), now, zone)
        assertTrue(json.contains("\"duration_minutes\": 480"))
        assertTrue(json.contains("\"pickups\": [\"2026-03-02T03:00-05:00\"]"))
        assertTrue(json.contains("\"wake_source\": \"alarm\""))
        assertNotNull(json)
    }

    @Test
    fun jsonNamesItsFormatAndGivesEachSessionItsId() {
        val json = SleepMath.toJson(listOf(night(1)), now, zone)
        assertTrue(json.contains("\"format\": \"sleepwell-sessions\""))
        assertTrue(json.contains("\"version\": 1"))
        assertTrue(json.contains("{\"id\": ${night(1).id}, \"date\": \"2026-03-02\""))
    }

    @Test
    fun jsonOfNothingIsAnEmptyList() {
        assertTrue(SleepMath.toJson(emptyList(), now, zone).contains("\"sessions\": [\n  ]"))
    }

    @Test
    fun dailySeriesKeepsTheSessionIdsForDrillDown() {
        val nap = SleepSession(at(2026, 3, 3, 14), at(2026, 3, 3, 15), WakeSource.MANUAL)
        val series = SleepMath.dailySeries(listOf(night(1), nap), LocalDate.of(2026, 3, 3), 2, now, zone)
        assertEquals(listOf(night(1).id), series[0].sessionIds)
        assertEquals(listOf(nap.id), series[1].sessionIds)
        assertEquals(1, series[1].sessions)
    }

    @Test
    fun scheduleBarsRunFromTheEveningBeforeAcrossMidnight() {
        val bar = SleepMath.nightBars(listOf(night(1)), now, zone).single()
        assertEquals(LocalDate.of(2026, 3, 2), bar.date)
        assertEquals(11 * 60, bar.startOffsetMin)
        assertEquals(19 * 60, bar.endOffsetMin)
        assertEquals(23 * 60, SleepMath.offsetToClockMinute(bar.startOffsetMin))
        assertEquals(7 * 60, SleepMath.offsetToClockMinute(bar.endOffsetMin))
    }

    @Test
    fun scheduleAxisCoversTheDataAndIsAtLeastTwelveHours() {
        assertEquals(360 to 1320, SleepMath.scheduleAxis(emptyList()))
        val bars = SleepMath.nightBars(listOf(night(1)), now, zone)
        val (lo, hi) = SleepMath.scheduleAxis(bars)
        assertTrue(lo <= 660 && hi >= 1140 && hi - lo >= 720)
        assertEquals(0, lo % 120)
        assertEquals(0, hi % 120)
        val nap = SleepSession(at(2026, 3, 3, 14), at(2026, 3, 3, 16), WakeSource.MANUAL)
        val (_, hiNap) = SleepMath.scheduleAxis(SleepMath.nightBars(listOf(night(1), nap), now, zone))
        assertTrue(hiNap >= 1680)
    }

    @Test
    fun snoozesAreExportedAndAveraged() {
        val s = night(1).copy(snoozes = 2)
        assertTrue(SleepMath.toCsv(listOf(s), now, zone).lines()[1].contains(",0,2,alarm,"))
        assertTrue(SleepMath.toJson(listOf(s), now, zone).contains("\"snoozes\": 2"))
        val sum = SleepMath.summarize(listOf(s, night(3)), LocalDate.of(2026, 3, 4), 7, now, zone)
        assertEquals(1.0, sum.averageSnoozes, 1e-9)
    }

    @Test
    fun durationsFormatReadably() {
        assertEquals("0m", SleepMath.formatDuration(0))
        assertEquals("45m", SleepMath.formatDuration(45 * 60_000L))
        assertEquals("8h", SleepMath.formatDuration(8 * h))
        assertEquals("7h 32m", SleepMath.formatDuration(7 * h + 32 * 60_000L))
        assertEquals("0m", SleepMath.formatDuration(-5))
    }

    @Test
    fun chartAxisIsAtLeastEightEvenHours() {
        assertEquals(8, SleepMath.axisMaxHours(0))
        assertEquals(8, SleepMath.axisMaxHours(7 * h))
        assertEquals(10, SleepMath.axisMaxHours(9 * h))
        assertEquals(10, SleepMath.axisMaxHours(9 * h + 1))
        assertEquals(12, SleepMath.axisMaxHours(11 * h + 1))
    }

    @Test
    fun sleepAcrossMidnightIsOneUnsplitBarOnTheWakeDay() {
        val s = SleepSession(at(2026, 3, 4, 22), at(2026, 3, 5, 6), WakeSource.ALARM) // Wed 22:00 -> Thu 06:00
        val series = SleepMath.dailySeries(listOf(s), LocalDate.of(2026, 3, 5), 2, now, zone)
        assertEquals(0L, series[0].totalMs)
        assertEquals(8 * h, series[1].totalMs)
    }

    @Test
    fun fragmentsOfOneNightMergeButDistantSessionsDoNot() {
        val a = SleepSession(at(2026, 3, 4, 22), at(2026, 3, 5, 2), WakeSource.SUPERSEDED)
        val b = SleepSession(at(2026, 3, 5, 3), at(2026, 3, 5, 7), WakeSource.ALARM) // 1 h gap
        val nap = SleepSession(at(2026, 3, 5, 14), at(2026, 3, 5, 15), WakeSource.MANUAL) // 7 h later
        val ns = SleepMath.nights(listOf(b, nap, a), now, zone)
        assertEquals(2, ns.size)
        assertEquals(8 * h, ns[0].sleepMs) // 4 h + 4 h, the 1 h gap isn't sleep
        assertEquals(at(2026, 3, 4, 22), ns[0].startedAt)
        assertEquals(at(2026, 3, 5, 7), ns[0].endedAt)
        assertEquals(listOf(a.id, b.id), ns[0].sessionIds)
        val bars = SleepMath.nightBars(listOf(a, b, nap), now, zone)
        assertEquals(2, bars.size)
        assertEquals(10 * 60, bars[0].startOffsetMin)
        assertEquals(19 * 60, bars[0].endOffsetMin)
    }

    @Test
    fun summaryMatchesTheChartSeries() {
        val a = SleepSession(at(2026, 3, 1, 22), at(2026, 3, 2, 2), WakeSource.SUPERSEDED, pickups = listOf(at(2026, 3, 2, 1)))
        val b = SleepSession(at(2026, 3, 2, 3), at(2026, 3, 2, 7), WakeSource.ALARM) // same night, 8 h total
        val blip = SleepSession(at(2026, 3, 2, 9), at(2026, 3, 2, 9, 10), WakeSource.MANUAL)
        val other = SleepSession(at(2026, 3, 3, 23), at(2026, 3, 4, 5), WakeSource.ALARM) // 6 h
        val all = listOf(a, b, blip, other)
        val end = LocalDate.of(2026, 3, 4)
        val series = SleepMath.dailySeries(all, end, 7, now, zone).filter { it.totalMs > 0 }
        val sum = SleepMath.summarize(all, end, 7, now, zone)
        assertEquals(series.size, sum.nights)
        assertEquals(series.sumOf { it.totalMs } / series.size, sum.averageMs)
        assertEquals(series.maxOf { it.totalMs }, sum.longestMs)
        assertEquals(series.minOf { it.totalMs }, sum.shortestMs)
        assertEquals(8 * h + 10 * 60_000L, series[0].totalMs) // blip 10 min, 2 h after waking: its own session
        assertEquals(0.5, sum.averagePickups, 1e-9)
        // bedtime uses the first fragment's start (22:00 and 23:00)
        assertEquals(22 * 60 + 30, sum.averageStartMinuteOfDay)
    }
}
