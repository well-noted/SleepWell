package com.wellnoted.sleeptimer.timer

import com.wellnoted.sleeptimer.timer.TimerMath.MINUTE_MS
import com.wellnoted.sleeptimer.timer.TimerState.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerMathTest {

    private val now = 1_700_000_000_000L
    private val fade30s = 30_000L

    // start

    @Test
    fun startSetsEndFromNowAndMinutes() {
        val t = TimerMath.start(now, 30, fade30s)
        assertEquals(now, t.startedAt)
        assertEquals(now + 30 * MINUTE_MS, t.endAt)
        assertEquals(30 * MINUTE_MS, t.remainingMs(now))
    }

    @Test
    fun startClampsMinutesToDialRange() {
        assertEquals(now + 1 * MINUTE_MS, TimerMath.start(now, 0, 0).endAt)
        assertEquals(now + 120 * MINUTE_MS, TimerMath.start(now, 500, 0).endAt)
    }

    @Test
    fun remainingNeverGoesNegative() {
        val t = TimerMath.start(now, 1, 0)
        assertEquals(0L, t.remainingMs(t.endAt + 5_000))
    }

    @Test
    fun phasesFollowWallClock() {
        val t = TimerMath.start(now, 10, fade30s)
        assertEquals(Phase.COUNTING, t.phaseAt(now))
        assertEquals(Phase.COUNTING, t.phaseAt(t.endAt - fade30s - 1))
        assertEquals(Phase.FADING, t.phaseAt(t.endAt - fade30s))
        assertEquals(Phase.FADING, t.phaseAt(t.endAt - 1))
        assertEquals(Phase.ENDED, t.phaseAt(t.endAt))
    }

    @Test
    fun noFadeMeansFadeStartIsEnd() {
        val t = TimerMath.start(now, 10, 0)
        assertEquals(t.endAt, t.fadeStartAt)
        assertEquals(Phase.COUNTING, t.phaseAt(t.endAt - 1))
    }

    @Test
    fun fadeLongerThanTimerStartsAtTimerStart() {
        val t = TimerMath.start(now, 1, 120_000)
        assertEquals(now, t.fadeStartAt)
        assertEquals(Phase.FADING, t.phaseAt(now))
    }

    // +10

    @Test
    fun extendAddsTenMinutesToEnd() {
        val t = TimerMath.start(now, 30, fade30s)
        val extended = TimerMath.extend(t) as TimerState.Running
        assertEquals(t.endAt + 10 * MINUTE_MS, extended.endAt)
        assertEquals(t.startedAt, extended.startedAt)
    }

    @Test
    fun extendMovesFadeStartWithEnd() {
        val t = TimerMath.start(now, 30, fade30s)
        val extended = TimerMath.extend(t) as TimerState.Running
        assertEquals(t.fadeStartAt + 10 * MINUTE_MS, extended.fadeStartAt)
        assertEquals(extended.endAt - fade30s, extended.fadeStartAt)
    }

    @Test
    fun extendDuringFadeReturnsToCounting() {
        val t = TimerMath.start(now, 30, fade30s)
        val midFade = t.endAt - 10_000
        assertEquals(Phase.FADING, t.phaseAt(midFade))
        val extended = TimerMath.extend(t) as TimerState.Running
        assertEquals(Phase.COUNTING, extended.phaseAt(midFade))
        assertEquals(10 * MINUTE_MS + 10_000, extended.remainingMs(midFade))
    }

    @Test
    fun extendStacks() {
        val t = TimerMath.start(now, 5, 0)
        val twice = TimerMath.extend(TimerMath.extend(t)) as TimerState.Running
        assertEquals(now + 25 * MINUTE_MS, twice.endAt)
    }

    @Test
    fun extendIdleStaysIdle() {
        assertEquals(TimerState.Idle, TimerMath.extend(TimerState.Idle))
    }

    // stop

    @Test
    fun stopAlwaysReturnsIdle() {
        assertEquals(TimerState.Idle, TimerMath.stop(TimerMath.start(now, 30, fade30s)))
        assertEquals(TimerState.Idle, TimerMath.stop(TimerState.Idle))
    }

    // fade schedule

    @Test
    fun fadeStepsGoDownOneAtATimeToZeroAtEnd() {
        val t = TimerMath.start(now, 10, fade30s)
        val steps = TimerMath.fadeSteps(15, t.fadeStartAt, t.endAt)
        assertEquals(15, steps.size)
        assertEquals((14 downTo 0).toList(), steps.map { it.volume })
        assertEquals(t.endAt, steps.last().atMs)
        assertEquals(t.fadeStartAt + 2_000, steps.first().atMs)
        assertTrue(steps.zipWithNext().all { (a, b) -> b.atMs > a.atMs })
    }

    @Test
    fun fadeStepsStayInsideFadeWindow() {
        val steps = TimerMath.fadeSteps(7, 1_000, 31_000)
        assertTrue(steps.all { it.atMs in 1_001..31_000 })
    }

    @Test
    fun fadeFromSilenceHasNoSteps() {
        assertTrue(TimerMath.fadeSteps(0, 0, 30_000).isEmpty())
    }

    @Test
    fun zeroLengthFadeDropsStraightToZeroAtEnd() {
        val steps = TimerMath.fadeSteps(10, 5_000, 5_000)
        assertTrue(steps.all { it.atMs == 5_000L })
        assertEquals(0, steps.last().volume)
    }

    @Test
    fun volumeAtFollowsSchedule() {
        // 10 steps over 10 s: one step per second.
        assertEquals(10, TimerMath.volumeAt(10, 0, 10_000, 0))
        assertEquals(10, TimerMath.volumeAt(10, 0, 10_000, 999))
        assertEquals(9, TimerMath.volumeAt(10, 0, 10_000, 1_000))
        assertEquals(5, TimerMath.volumeAt(10, 0, 10_000, 5_500))
        assertEquals(0, TimerMath.volumeAt(10, 0, 10_000, 10_000))
    }

    @Test
    fun nextFadeStepAtFallsBackToEnd() {
        assertEquals(1_000L, TimerMath.nextFadeStepAt(10, 0, 10_000, 0))
        assertEquals(6_000L, TimerMath.nextFadeStepAt(10, 0, 10_000, 5_000))
        assertEquals(10_000L, TimerMath.nextFadeStepAt(0, 0, 10_000, 0))
    }

    // display and dial

    @Test
    fun formatRemainingRoundsUpToWholeSeconds() {
        assertEquals("30:00", TimerMath.formatRemaining(30 * MINUTE_MS))
        assertEquals("30:00", TimerMath.formatRemaining(30 * MINUTE_MS - 1))
        assertEquals("00:01", TimerMath.formatRemaining(1))
        assertEquals("00:00", TimerMath.formatRemaining(0))
        assertEquals("130:00", TimerMath.formatRemaining(130 * MINUTE_MS))
    }

    @Test
    fun sweepFractionIsRemainingOverDial() {
        assertEquals(0.25f, TimerMath.sweepFraction(30 * MINUTE_MS), 0.0001f)
        assertEquals(1f, TimerMath.sweepFraction(130 * MINUTE_MS), 0.0001f)
        assertEquals(0f, TimerMath.sweepFraction(-5), 0.0001f)
    }

    @Test
    fun minutesForAngleMapsOneTurnToDialRange() {
        assertEquals(30, TimerMath.minutesForAngle(90f, null))
        assertEquals(60, TimerMath.minutesForAngle(180f, null))
        assertEquals(1, TimerMath.minutesForAngle(0f, null))
        assertEquals(120, TimerMath.minutesForAngle(359.9f, null))
    }

    @Test
    fun minutesForAngleDoesNotWrapPastTwelveOClock() {
        assertEquals(120, TimerMath.minutesForAngle(3f, previous = 118))
        assertEquals(1, TimerMath.minutesForAngle(357f, previous = 2))
        assertEquals(119, TimerMath.minutesForAngle(357f, previous = 118))
    }
}
