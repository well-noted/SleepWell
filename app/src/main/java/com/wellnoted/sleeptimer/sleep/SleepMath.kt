package com.wellnoted.sleeptimer.sleep

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Total sleep attributed to one calendar day (the day the user woke up). */
data class DailySleep(val date: LocalDate, val totalMs: Long, val sessionIds: List<Long> = emptyList()) {
    val sessions: Int get() = sessionIds.size
}

/**
 * One session placed on a "sleep schedule" chart. Offsets are minutes of wall-clock time after the
 * noon before the day the user woke up, so an evening-to-morning sleep is one continuous bar
 * (23:00 to 07:00 is 660 to 1140).
 */
data class NightBar(val sessionId: Long, val date: LocalDate, val startOffsetMin: Int, val endOffsetMin: Int)

/** One continuous night (or nap): one or more sessions merged by [SleepMath.nights]. */
data class SleepNight(
    /** The day the night ended on. */
    val date: LocalDate,
    val startedAt: Long,
    val endedAt: Long,
    /** Sleep time, excluding gaps between merged fragments. */
    val sleepMs: Long,
    val sessionIds: List<Long>,
    val pickups: Int,
    val snoozes: Int,
)

data class SleepSummary(
    val nights: Int,
    val averageMs: Long,
    val longestMs: Long,
    val shortestMs: Long,
    /** Average fall-asleep time as minutes after midnight, 0..1439; null with no data. */
    val averageStartMinuteOfDay: Int?,
    val averageEndMinuteOfDay: Int?,
    /** Spread of the fall-asleep time in minutes (lower is more regular); null with fewer than 2 nights. */
    val startSpreadMinutes: Int?,
    val averagePickups: Double,
    val averageSnoozes: Double = 0.0,
)

/** Pure calculations over recorded sessions. Everything takes the time zone explicitly so it can be tested. */
object SleepMath {
    /** An open session older than this is assumed forgotten and closed. */
    const val MAX_SESSION_MS = 16 * 60 * 60_000L

    /** Anything shorter is ignored in stats and charts (an accidental tap, not sleep). */
    const val MIN_SESSION_MS = 5 * 60_000L

    /** Unlocks closer together than this count as one pickup. */
    const val PICKUP_DEBOUNCE_MS = 2 * 60_000L

    /** Sessions closer together than this are one night (a brief wake, a restarted timer). */
    const val MERGE_GAP_MS = 2 * 60 * 60_000L

    const val DAY_MINUTES = 24 * 60

    fun isCountable(s: SleepSession, now: Long): Boolean = s.durationMs(now) >= MIN_SESSION_MS

    /** The day a session counts towards: the day the user woke up (or today, if still asleep). */
    fun dayOf(s: SleepSession, now: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(s.endedAt ?: now).atZone(zone).toLocalDate()

    /** True if [at] should be recorded as a new pickup after the last one. */
    fun shouldRecordPickup(session: SleepSession, at: Long): Boolean {
        if (at <= session.startedAt) return false
        val last = session.pickups.maxOrNull() ?: return true
        return at - last >= PICKUP_DEBOUNCE_MS
    }

    /**
     * Completed, countable sessions merged into nights: sessions separated by less than
     * [MERGE_GAP_MS] (a brief wake, a timer restarted, a superseded session) become one night.
     * A night is never split across days; it counts towards the day of its final wake-up.
     * [SleepNight.sleepMs] sums the sleep time of the fragments (gaps are not counted).
     */
    fun nights(sessions: List<SleepSession>, now: Long, zone: ZoneId): List<SleepNight> {
        val sorted = sessions.filter { !it.isOpen && isCountable(it, now) }.sortedBy { it.startedAt }
        val out = ArrayList<SleepNight>()
        var group = ArrayList<SleepSession>()
        var groupEnd = 0L
        fun flush() {
            if (group.isEmpty()) return
            var sleep = 0L
            var cursor = group.first().startedAt
            for (g in group) {
                sleep += (g.endedAt!! - maxOf(g.startedAt, cursor)).coerceAtLeast(0)
                cursor = maxOf(cursor, g.endedAt)
            }
            out += SleepNight(
                date = Instant.ofEpochMilli(groupEnd).atZone(zone).toLocalDate(),
                startedAt = group.first().startedAt,
                endedAt = groupEnd,
                sleepMs = sleep,
                sessionIds = group.map { it.id },
                pickups = group.sumOf { it.pickups.size },
                snoozes = group.sumOf { it.snoozes },
            )
            group = ArrayList()
        }
        for (s in sorted) {
            if (group.isNotEmpty() && s.startedAt - groupEnd >= MERGE_GAP_MS) flush()
            group += s
            groupEnd = if (group.size == 1) s.endedAt!! else maxOf(groupEnd, s.endedAt!!)
        }
        flush()
        return out
    }

    /**
     * One entry per day for the last [days] days ending [endDate], oldest first, including days
     * with no sleep (total 0) so charts have a continuous axis. Each night counts whole towards
     * the day it ended on.
     */
    fun dailySeries(sessions: List<SleepSession>, endDate: LocalDate, days: Int, now: Long, zone: ZoneId): List<DailySleep> {
        require(days > 0)
        val byDay = nights(sessions, now, zone).groupBy { it.date }
        return (days - 1 downTo 0).map { back ->
            val date = endDate.minusDays(back.toLong())
            val list = byDay[date].orEmpty()
            DailySleep(date, list.sumOf { it.sleepMs }, list.flatMap { it.sessionIds })
        }
    }

    /**
     * Stats over the same per-day totals the chart draws ([dailySeries], days with sleep only), so
     * the average equals the chart's dashed line. Bedtime and wake time come from the longest
     * night of each day (so a nap doesn't skew them); pickups and snoozes are per day.
     */
    fun summarize(sessions: List<SleepSession>, endDate: LocalDate, days: Int, now: Long, zone: ZoneId): SleepSummary {
        val firstDate = endDate.minusDays((days - 1).toLong())
        val series = dailySeries(sessions, endDate, days, now, zone).filter { it.totalMs > 0 }
        if (series.isEmpty()) return SleepSummary(0, 0, 0, 0, null, null, null, 0.0, 0.0)

        val byDay = nights(sessions, now, zone).filter { it.date in firstDate..endDate }.groupBy { it.date }
        val main = series.map { d -> byDay.getValue(d.date).maxBy { it.sleepMs } }
        val totals = series.map { it.totalMs }
        val startMinutes = main.map { minuteOfDay(it.startedAt, zone) }
        val endMinutes = main.map { minuteOfDay(it.endedAt, zone) }
        val dayNights = series.flatMap { byDay.getValue(it.date) }
        return SleepSummary(
            nights = series.size,
            averageMs = totals.sum() / totals.size,
            longestMs = totals.max(),
            shortestMs = totals.min(),
            averageStartMinuteOfDay = circularMeanMinutes(startMinutes),
            averageEndMinuteOfDay = circularMeanMinutes(endMinutes),
            startSpreadMinutes = if (main.size >= 2) circularSpreadMinutes(startMinutes) else null,
            averagePickups = dayNights.sumOf { it.pickups }.toDouble() / series.size,
            averageSnoozes = dayNights.sumOf { it.snoozes }.toDouble() / series.size,
        )
    }

    fun minuteOfDay(epochMs: Long, zone: ZoneId): Int {
        val t = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalTime()
        return t.hour * 60 + t.minute
    }

    /**
     * Mean time of day, treating the clock as a circle so 23:30 and 00:30 average to midnight,
     * not noon.
     */
    fun circularMeanMinutes(minutes: List<Int>): Int? {
        if (minutes.isEmpty()) return null
        val (sumSin, sumCos) = unitVectorSum(minutes)
        if (abs(sumSin) < 1e-9 && abs(sumCos) < 1e-9) return null
        val angle = atan2(sumSin, sumCos)
        val m = Math.round(angle / (2 * Math.PI) * DAY_MINUTES).toInt()
        return ((m % DAY_MINUTES) + DAY_MINUTES) % DAY_MINUTES
    }

    /** Circular standard deviation in minutes. */
    fun circularSpreadMinutes(minutes: List<Int>): Int? {
        if (minutes.size < 2) return null
        val (sumSin, sumCos) = unitVectorSum(minutes)
        val r = (sqrt(sumSin * sumSin + sumCos * sumCos) / minutes.size).coerceIn(1e-9, 1.0)
        val sd = sqrt(-2 * kotlin.math.ln(r))
        return Math.round(sd / (2 * Math.PI) * DAY_MINUTES).toInt()
    }

    private fun unitVectorSum(minutes: List<Int>): Pair<Double, Double> {
        var s = 0.0
        var c = 0.0
        for (m in minutes) {
            val a = m.toDouble() / DAY_MINUTES * 2 * Math.PI
            s += sin(a)
            c += cos(a)
        }
        return s to c
    }

    /** Every merged night as one bar on the sleep-schedule chart (first fragment's id as the bar id). */
    fun nightBars(sessions: List<SleepSession>, now: Long, zone: ZoneId): List<NightBar> =
        nights(sessions, now, zone).map { n ->
            val anchor = n.date.minusDays(1).atTime(12, 0)
            fun off(ms: Long) = java.time.temporal.ChronoUnit.MINUTES.between(anchor, Instant.ofEpochMilli(ms).atZone(zone).toLocalDateTime()).toInt()
            NightBar(n.sessionIds.first(), n.date, off(n.startedAt), off(n.endedAt))
        }

    /**
     * The visible time range (offset minutes, multiples of two hours) for a schedule chart: it
     * covers every bar, is at least 12 hours tall, and defaults to 6 pm to 10 am with no data.
     */
    fun scheduleAxis(bars: List<NightBar>): Pair<Int, Int> {
        if (bars.isEmpty()) return 360 to 1320
        var lo = Math.floorDiv(bars.minOf { it.startOffsetMin }, 120) * 120
        var hi = -Math.floorDiv(-bars.maxOf { it.endOffsetMin }, 120) * 120
        lo = lo.coerceAtLeast(0)
        if (hi - lo < 720) hi = lo + 720
        return lo to hi
    }

    /** Wall-clock minute of the day for a schedule offset. */
    fun offsetToClockMinute(offsetMin: Int): Int = (720 + offsetMin) % DAY_MINUTES

    /** "7h 32m", "45m", or "0m". */
    fun formatDuration(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0) + 30_000) / 60_000
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    /** Top of a chart's hour axis: the data's maximum rounded up to an even hour, at least 8 h. */
    fun axisMaxHours(maxMs: Long): Int {
        val hours = Math.ceil(maxMs / 3_600_000.0).toInt()
        return maxOf(8, hours + hours % 2)
    }

    // Export

    const val CSV_HEADER = "date,fell_asleep,woke_up,duration_minutes,pickups,snoozes,wake_source,timer_minutes"

    /** One row per completed session, oldest first. Timestamps are ISO-8601 with the zone offset. */
    fun toCsv(sessions: List<SleepSession>, now: Long, zone: ZoneId): String {
        val sb = StringBuilder(CSV_HEADER).append('\n')
        for (s in completed(sessions)) {
            sb.append(dayOf(s, now, zone)).append(',')
                .append(iso(s.startedAt, zone)).append(',')
                .append(iso(s.endedAt!!, zone)).append(',')
                .append(s.durationMs(now) / 60_000).append(',')
                .append(s.pickups.size).append(',')
                .append(s.snoozes).append(',')
                .append(s.wakeSource?.name?.lowercase().orEmpty()).append(',')
                .append(s.timerMinutes?.toString().orEmpty()).append('\n')
        }
        return sb.toString()
    }

    /** Names the JSON export's layout for apps that read it. */
    const val JSON_FORMAT = "sleepwell-sessions"

    /** Raised only when a change would break an app reading the export; new fields don't count. */
    const val JSON_VERSION = 1

    /**
     * Same data as [toCsv] as a JSON document, including the individual pickup times. Each
     * session's `id` is [SleepSession.id], which a [NightLink] opens.
     */
    fun toJson(sessions: List<SleepSession>, now: Long, zone: ZoneId): String {
        val sb = StringBuilder("{\n  \"app\": \"SleepWell\",\n")
            .append("  \"format\": \"").append(JSON_FORMAT).append("\",\n")
            .append("  \"version\": ").append(JSON_VERSION).append(",\n")
            .append("  \"sessions\": [")
        completed(sessions).forEachIndexed { i, s ->
            if (i > 0) sb.append(',')
            sb.append("\n    {")
                .append("\"id\": ").append(s.id).append(", ")
                .append("\"date\": \"").append(dayOf(s, now, zone)).append("\", ")
                .append("\"fell_asleep\": \"").append(iso(s.startedAt, zone)).append("\", ")
                .append("\"woke_up\": \"").append(iso(s.endedAt!!, zone)).append("\", ")
                .append("\"duration_minutes\": ").append(s.durationMs(now) / 60_000).append(", ")
                .append("\"snoozes\": ").append(s.snoozes).append(", ")
                .append("\"wake_source\": ").append(s.wakeSource?.let { "\"${it.name.lowercase()}\"" } ?: "null").append(", ")
                .append("\"timer_minutes\": ").append(s.timerMinutes ?: "null").append(", ")
                .append("\"pickups\": [").append(s.pickups.joinToString(", ") { "\"${iso(it, zone)}\"" }).append("]")
                .append('}')
        }
        sb.append("\n  ]\n}\n")
        return sb.toString()
    }

    private fun completed(sessions: List<SleepSession>) =
        sessions.filter { !it.isOpen }.sortedBy { it.startedAt }

    private fun iso(epochMs: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).toOffsetDateTime().withNano(0).toString()
}
