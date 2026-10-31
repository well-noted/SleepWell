package com.wellnoted.sleeptimer.timer

import kotlin.math.roundToInt

/**
 * The timer is stored as absolute wall-clock times (not a tick count), so rotation,
 * process death and alarm wake-ups all recompute the same answer from [Running.endAt].
 */
sealed interface TimerState {
    data object Idle : TimerState

    data class Running(
        val startedAt: Long,
        val endAt: Long,
        /** Fade length captured when the timer started; 0 means no fade. */
        val fadeMs: Long,
    ) : TimerState {
        /** The fade ends exactly at [endAt]; a timer shorter than the fade fades over its whole length. */
        val fadeStartAt: Long
            get() = if (fadeMs <= 0) endAt else maxOf(startedAt, endAt - fadeMs)

        fun remainingMs(now: Long): Long = (endAt - now).coerceAtLeast(0)

        fun phaseAt(now: Long): Phase = when {
            now >= endAt -> Phase.ENDED
            now >= fadeStartAt -> Phase.FADING
            else -> Phase.COUNTING
        }
    }

    enum class Phase { COUNTING, FADING, ENDED }
}

data class FadeStep(val atMs: Long, val volume: Int)

object TimerMath {
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 120
    const val DEFAULT_MINUTES = 30
    const val EXTEND_MINUTES = 10

    /** Minutes represented by one full turn of the dial. */
    const val DIAL_MINUTES = 120

    const val DEFAULT_FADE_SECONDS = 30
    const val MIN_FADE_SECONDS = 5
    const val MAX_FADE_SECONDS = 120

    const val MINUTE_MS = 60_000L

    fun clampMinutes(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun start(now: Long, minutes: Int, fadeMs: Long): TimerState.Running =
        TimerState.Running(
            startedAt = now,
            endAt = now + clampMinutes(minutes) * MINUTE_MS,
            fadeMs = fadeMs.coerceAtLeast(0),
        )

    /** Moves the end, and with it the fade start, later. Extending an idle timer does nothing. */
    fun extend(state: TimerState, minutes: Int = EXTEND_MINUTES): TimerState = when (state) {
        is TimerState.Running -> state.copy(endAt = state.endAt + minutes * MINUTE_MS)
        TimerState.Idle -> TimerState.Idle
    }

    @Suppress("UNUSED_PARAMETER")
    fun stop(state: TimerState): TimerState = TimerState.Idle

    /**
     * Volume steps from [startVolume] down to 0, evenly spread so the last step (volume 0)
     * lands exactly on [endAt]. Empty when there is nothing to lower.
     */
    fun fadeSteps(startVolume: Int, fadeStartAt: Long, endAt: Long): List<FadeStep> {
        if (startVolume <= 0) return emptyList()
        val duration = (endAt - fadeStartAt).coerceAtLeast(0)
        return (1..startVolume).map { i ->
            FadeStep(atMs = fadeStartAt + duration * i / startVolume, volume = startVolume - i)
        }
    }

    /** The volume the fade should be at by [now]. */
    fun volumeAt(startVolume: Int, fadeStartAt: Long, endAt: Long, now: Long): Int =
        fadeSteps(startVolume, fadeStartAt, endAt).lastOrNull { it.atMs <= now }?.volume ?: startVolume.coerceAtLeast(0)

    /** When the next fade step is due after [now]; [endAt] once there are none left. */
    fun nextFadeStepAt(startVolume: Int, fadeStartAt: Long, endAt: Long, now: Long): Long =
        fadeSteps(startVolume, fadeStartAt, endAt).firstOrNull { it.atMs > now }?.atMs ?: endAt

    /** "mm:ss", rounding up so a fresh 30-minute timer reads 30:00 rather than 29:59. */
    fun formatRemaining(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0) + 999) / 1000
        return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }

    /** How much of the ring is filled for a given remaining time, 0..1. */
    fun sweepFraction(remainingMs: Long): Float =
        (remainingMs.toFloat() / (DIAL_MINUTES * MINUTE_MS)).coerceIn(0f, 1f)

    /**
     * Converts a dial angle (degrees clockwise from 12 o'clock) to minutes. With [previous] set
     * (i.e. mid-drag), the value sticks at the top or bottom of the range instead of wrapping
     * across 12 o'clock from 120 to 1 or back.
     */
    fun minutesForAngle(angleDegrees: Float, previous: Int?): Int {
        val normalized = ((angleDegrees % 360f) + 360f) % 360f
        val raw = (normalized / 360f * DIAL_MINUTES).roundToInt()
        val high = MAX_MINUTES * 3 / 4
        val low = MAX_MINUTES / 4
        val value = when {
            previous != null && previous >= high && raw < low -> MAX_MINUTES
            previous != null && previous <= low && raw > high -> MIN_MINUTES
            else -> raw
        }
        return clampMinutes(value)
    }
}
