package com.wellnoted.sleeptimer.sleep

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * One wake-up alarm. An empty [days] set means "once": it rings at the next occurrence of the time
 * and then turns itself off. [skippedTrigger] is the one occurrence the user skipped (for a day they
 * woke before the alarm); the alarm carries on as normal after it.
 */
data class AlarmEntry(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val enabled: Boolean = true,
    val label: String = "",
    /** Ringtone URI string, or null for the system default alarm sound. */
    val toneUri: String? = null,
    val skippedTrigger: Long = 0L,
) {
    val repeats: Boolean get() = days.isNotEmpty()
}

object AlarmSchedule {
    /** How long before an alarm rings the "coming up" notification (with Skip) appears. */
    const val UPCOMING_LEAD_MS = 10 * 60_000L

    /** The next time [e] will ring after [now], or null if it is off (or has no future occurrence). */
    fun nextTrigger(e: AlarmEntry, now: Long, zone: ZoneId): Long? {
        if (!e.enabled) return null
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        // Eight days covers every weekday, plus one extra if the next occurrence was skipped.
        for (offset in 0..8) {
            val date = today.plusDays(offset.toLong())
            if (e.repeats && date.dayOfWeek !in e.days) continue
            val ms = date.atTime(e.hour.coerceIn(0, 23), e.minute.coerceIn(0, 59)).atZone(zone).toInstant().toEpochMilli()
            if (ms > now && ms != e.skippedTrigger) return ms
        }
        return null
    }

    /** The alarm that will ring soonest, with its time; null if none is on. */
    fun nextAlarm(entries: List<AlarmEntry>, now: Long, zone: ZoneId): Pair<AlarmEntry, Long>? =
        entries.mapNotNull { e -> nextTrigger(e, now, zone)?.let { e to it } }.minByOrNull { it.second }

    /** True when [trigger] is close enough that the heads-up notification should be showing. */
    fun isUpcoming(trigger: Long, now: Long): Boolean = trigger > now && trigger - now <= UPCOMING_LEAD_MS

    /** Applies a skip: a repeating alarm skips just that occurrence, a one-time alarm turns off. */
    fun skip(e: AlarmEntry, trigger: Long): AlarmEntry =
        if (e.repeats) e.copy(skippedTrigger = trigger) else e.copy(enabled = false)

    /** Bit per day (Monday = bit 0), for compact storage. */
    fun daysToMask(days: Set<DayOfWeek>): Int = days.fold(0) { m, d -> m or (1 shl (d.value - 1)) }

    fun maskToDays(mask: Int): Set<DayOfWeek> = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
}
