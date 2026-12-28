package com.wellnoted.sleeptimer.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterLogicTest {
    private val min = 60_000L
    private val start = 1_700_000_000_000L
    private fun running(minutes: Int) = CharacterContext(true, start, start + minutes * min)

    @Test
    fun idleWhenNothingIsHappening() {
        assertEquals(CharacterAnim.IDLE, CharacterLogic.resting(CharacterContext(false), start))
    }

    @Test
    fun settlesDownWhenTimerStarts() {
        val anim = CharacterLogic.resting(running(30), start + min)
        assertTrue(anim == CharacterAnim.SETTLE_TV || anim == CharacterAnim.SETTLE_HEADPHONES)
    }

    @Test
    fun settleVariantIsStableWithinATimerAndAlternatesBetweenThem() {
        val a = CharacterLogic.settleVariant(start)
        assertEquals(a, CharacterLogic.settleVariant(start))
        assertTrue(a != CharacterLogic.settleVariant(start + 1000))
    }

    @Test
    fun windsDownNearTheEnd() {
        val c = running(30) // wind-down = min(20% = 6 min, 10 min) = 6 min
        assertTrue(CharacterLogic.resting(c, start + 23 * min) != CharacterAnim.WINDDOWN)
        assertEquals(CharacterAnim.WINDDOWN, CharacterLogic.resting(c, start + 25 * min))
    }

    @Test
    fun windDownIsCappedAndFloored() {
        assertEquals(10 * min, CharacterLogic.windDownMs(120 * min))
        assertEquals(min, CharacterLogic.windDownMs(3 * min))
        assertEquals(30_000L, CharacterLogic.windDownMs(30_000L)) // never longer than the timer itself
    }

    @Test
    fun sleepsAfterTheTimerEndsUntilWoken() {
        assertEquals(CharacterAnim.ASLEEP, CharacterLogic.resting(CharacterContext(false, sleeping = true), start))
    }

    @Test
    fun ringingAlarmOverridesEverything() {
        val c = CharacterContext(false, sleeping = true, alarmRinging = true, awakeCelebration = true)
        assertEquals(CharacterAnim.ALARM_WAKE, CharacterLogic.resting(c, start))
    }

    @Test
    fun celebratesAfterWaking() {
        assertEquals(CharacterAnim.JUMP_ROPE, CharacterLogic.resting(CharacterContext(false, awakeCelebration = true), start))
    }

    @Test
    fun openingTheAppWavesByDayAndYawnsAtNight() {
        val idle = CharacterContext(false)
        assertEquals(CharacterAnim.WAVE, CharacterLogic.reaction(CharacterEvent.APP_OPENED, idle, 10))
        assertEquals(CharacterAnim.YAWN, CharacterLogic.reaction(CharacterEvent.APP_OPENED, idle, 22))
        assertEquals(CharacterAnim.YAWN, CharacterLogic.reaction(CharacterEvent.APP_OPENED, idle, 3))
        assertEquals(CharacterAnim.WAVE, CharacterLogic.reaction(CharacterEvent.APP_OPENED, idle, 5))
    }

    @Test
    fun openingTheAppWhileSleepingDoesNotWakeIt() {
        val asleep = CharacterContext(false, sleeping = true)
        assertNull(CharacterLogic.reaction(CharacterEvent.APP_OPENED, asleep, 8))
        assertNull(CharacterLogic.reaction(CharacterEvent.TAPPED, asleep, 8))
        assertEquals(CharacterAnim.WAKE_GENTLE, CharacterLogic.reaction(CharacterEvent.WOKEN_BY_TAP, asleep, 8))
    }

    @Test
    fun stoppingTheTimerGetsAReaction() {
        assertEquals(CharacterAnim.STOP_TIMER, CharacterLogic.reaction(CharacterEvent.TIMER_STOPPED, CharacterContext(false), 12))
    }

    @Test
    fun frameNamesArePaddedAndMatchTheArtPlan() {
        assertEquals("char_moony_wave_01", CharacterLogic.frameName("moony", CharacterAnim.WAVE, 1))
        assertEquals("char_moony_settle_headphones_05", CharacterLogic.frameName("moony", CharacterAnim.SETTLE_HEADPHONES, 5))
        assertEquals(51, CharacterAnim.entries.sumOf { it.frames })
    }

    @Test
    fun loopStartsAreInsideTheAnimation() {
        CharacterAnim.entries.forEach { assertTrue(it.key, it.loopFrom in 1..it.frames) }
        assertEquals(2, CharacterAnim.SETTLE_TV.loopFrom)
    }

    @Test
    fun tweenNamesFollowTheirFrame() {
        assertEquals("char_pillo_idle_01_t1", CharacterLogic.tweenFrameName("pillo", CharacterAnim.IDLE, 1, 1))
    }

    @Test
    fun onlyCalmAnimationsBreathe() {
        assertTrue(CharacterLogic.breathPeriodMs(CharacterAnim.ASLEEP)!! > CharacterLogic.breathPeriodMs(CharacterAnim.IDLE)!!)
        assertNull(CharacterLogic.breathPeriodMs(CharacterAnim.JUMP_ROPE))
    }

    @Test
    fun loopWrapsBackInOneStepAfterALongPause() {
        assertEquals(0.5f, CharacterLogic.wrapLoop(6.5f, 6, 0), 0.001f)
        assertEquals(3.5f, CharacterLogic.wrapLoop(30_003.5f, 6, 0), 0.001f)
        // An intro before loopStart is not repeated.
        assertEquals(2.5f, CharacterLogic.wrapLoop(30_006.5f, 6, 2), 0.001f)
    }
}
