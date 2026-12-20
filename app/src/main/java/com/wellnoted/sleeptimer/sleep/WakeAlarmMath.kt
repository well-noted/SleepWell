package com.wellnoted.sleeptimer.sleep

import java.time.Instant
import java.time.ZoneId

/** How the wake-up alarm gets your attention. */
enum class WakeMode(val plays: Boolean, val vibrates: Boolean) {
    SOUND_AND_VIBRATE(true, true),
    SOUND(true, false),
    VIBRATE(false, true),
}

object WakeAlarmMath {
    const val MIN_VOLUME_PERCENT = 10
    const val MAX_VOLUME_PERCENT = 100
    const val DEFAULT_VOLUME_PERCENT = 80

    /** Alarm-stream volume step for [percent] of a stream whose maximum step is [max] (never 0, so it can't be silent). */
    fun volumeStep(percent: Int, max: Int): Int =
        Math.round(max * percent.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT) / 100f).coerceIn(1, maxOf(1, max))

    const val SNOOZE_MINUTES = 10
    const val AUTO_SILENCE_MS = 10 * 60_000L

    /**
     * The next moment strictly after [now] when the local clock reads [hour]:[minute]. Computed on
     * the local date so it stays correct across daylight-saving changes; a time that doesn't
     * exist on a spring-forward day rolls to the following valid instant.
     */
    fun nextTrigger(now: Long, hour: Int, minute: Int, zone: ZoneId): Long {
        val nowZ = Instant.ofEpochMilli(now).atZone(zone)
        var candidate = nowZ.toLocalDate().atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).atZone(zone)
        if (!candidate.toInstant().isAfter(nowZ.toInstant())) {
            candidate = nowZ.toLocalDate().plusDays(1).atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).atZone(zone)
        }
        return candidate.toInstant().toEpochMilli()
    }

    fun snoozeTrigger(now: Long): Long = now + SNOOZE_MINUTES * 60_000L

    fun format(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)
}
