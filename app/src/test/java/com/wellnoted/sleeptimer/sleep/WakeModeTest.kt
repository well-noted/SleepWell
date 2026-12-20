package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeModeTest {
    @Test
    fun modesSayWhatTheyDo() {
        assertTrue(WakeMode.SOUND_AND_VIBRATE.plays && WakeMode.SOUND_AND_VIBRATE.vibrates)
        assertTrue(WakeMode.SOUND.plays && !WakeMode.SOUND.vibrates)
        assertTrue(!WakeMode.VIBRATE.plays && WakeMode.VIBRATE.vibrates)
    }

    @Test
    fun volumeStepScalesAndNeverReachesSilence() {
        assertEquals(6, WakeAlarmMath.volumeStep(80, 7))
        assertEquals(7, WakeAlarmMath.volumeStep(100, 7))
        assertEquals(1, WakeAlarmMath.volumeStep(10, 7))
        assertEquals(1, WakeAlarmMath.volumeStep(0, 7)) // clamped up to the minimum
        assertEquals(7, WakeAlarmMath.volumeStep(500, 7))
        assertEquals(1, WakeAlarmMath.volumeStep(80, 0))
        assertFalse(WakeAlarmMath.volumeStep(10, 15) == 0)
    }
}
