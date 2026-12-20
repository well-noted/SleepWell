package com.wellnoted.sleeptimer.sleep

/** What ended a sleep session. */
enum class WakeSource {
    /** The wake-up alarm was dismissed. */
    ALARM,

    /** The user tapped "I'm up" (notification or the character). */
    MANUAL,

    /** Nobody ended it; closed automatically after [SleepMath.MAX_SESSION_MS]. */
    TIMEOUT,

    /** A new timer ended before the previous session was closed. */
    SUPERSEDED,
}

/**
 * One night (or nap). Sleep is estimated to begin when the sleep timer ends, and to finish when
 * the user wakes up. [endedAt] is null while the session is still open.
 */
data class SleepSession(
    val startedAt: Long,
    val endedAt: Long? = null,
    val wakeSource: WakeSource? = null,
    /** Length of the timer that started this session, for context in exports. */
    val timerMinutes: Int? = null,
    /** Times the phone was unlocked during the session (the user stirred and picked it up). */
    val pickups: List<Long> = emptyList(),
    /** Times the wake-up alarm was snoozed during this session. */
    val snoozes: Int = 0,
) {
    val isOpen: Boolean get() = endedAt == null

    /** Sessions are identified by their start time; two can never begin at the same millisecond. */
    val id: Long get() = startedAt

    fun durationMs(now: Long): Long = ((endedAt ?: now) - startedAt).coerceAtLeast(0)
}
