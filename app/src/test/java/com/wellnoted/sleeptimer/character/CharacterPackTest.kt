package com.wellnoted.sleeptimer.character

import com.wellnoted.sleeptimer.character.CharacterAnim.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CharacterPackTest {
    @Test
    fun fullPackReturnsWhatIsAsked() {
        val pack = CharacterPack("a", "A")
        CharacterAnim.entries.forEach { assertEquals(it, pack.animFor(it)) }
    }

    @Test
    fun missingAnimationsFallBackToSomethingSensible() {
        val pack = CharacterPack("a", "A", setOf(IDLE, WAVE, SETTLE_TV, WAKE_GENTLE))
        assertEquals(SETTLE_TV, pack.animFor(SETTLE_HEADPHONES))
        assertEquals(WAKE_GENTLE, pack.animFor(ALARM_WAKE))
        assertEquals(WAVE, pack.animFor(JUMP_ROPE))
        assertEquals(WAVE, pack.animFor(YAWN))
        assertEquals(IDLE, pack.animFor(ASLEEP))
    }

    @Test
    fun packWithNothingShowsNothing() {
        assertNull(CharacterPack("a", "A", emptySet()).animFor(IDLE))
        assertNull(CharacterPack("a", "A", emptySet()).animFor(WAVE))
    }

    @Test
    fun unknownIdFallsBackToTheFirstPackOrNull() {
        assertEquals(CharacterPacks.all.firstOrNull(), CharacterPacks.byId("nope"))
    }
}
