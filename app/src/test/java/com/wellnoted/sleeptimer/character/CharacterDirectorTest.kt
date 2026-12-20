package com.wellnoted.sleeptimer.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CharacterDirectorTest {
    private val full = CharacterPack("t", "T")
    private val noExtras = CharacterPack("t", "T", setOf(CharacterAnim.IDLE, CharacterAnim.SETTLE_TV))

    /** The next [n] clips the director produces for [anim], with a fixed seed. */
    private fun sequence(anim: CharacterAnim, pack: CharacterPack, n: Int, seed: Int = 1): List<Clip> {
        val random = Random(seed)
        val out = mutableListOf(CharacterDirector.start(anim, pack, random))
        repeat(n - 1) { out += CharacterDirector.next(anim, pack, out.last(), random) }
        return out
    }

    @Test
    fun onlyTheCalmLoopingAnimationsAreDirected() {
        assertTrue(CharacterDirector.usesDirector(CharacterAnim.IDLE))
        assertTrue(CharacterDirector.usesDirector(CharacterAnim.SETTLE_TV))
        assertTrue(CharacterDirector.usesDirector(CharacterAnim.SETTLE_HEADPHONES))
        assertFalse(CharacterDirector.usesDirector(CharacterAnim.ASLEEP))
        assertFalse(CharacterDirector.usesDirector(CharacterAnim.WINDDOWN))
    }

    @Test
    fun everyClipUsesRealFramesAndHasADuration() {
        for (anim in listOf(CharacterAnim.IDLE, CharacterAnim.SETTLE_TV, CharacterAnim.SETTLE_HEADPHONES)) {
            for (seed in 1..20) {
                sequence(anim, full, 40, seed).forEach { c ->
                    assertTrue("$anim ${c.tag}", c.frames.isNotEmpty() && c.durationMs > 0 && c.frameMs > 0)
                    assertTrue("$anim ${c.tag} frames ${c.frames}", c.frames.all { it in 1..c.anim.frames })
                }
            }
        }
    }

    @Test
    fun afterEatingItSwaysForAGoodWhileBeforeEatingAgain() {
        for (seed in 1..30) {
            val clips = sequence(CharacterAnim.SETTLE_TV, full, 30, seed)
            clips.zipWithNext().filter { (a, _) -> a.tag == "eat" }.forEach { (_, after) ->
                assertEquals("sway", after.tag)
                assertTrue(after.holdMs >= 4_000)
                assertEquals(Motion.SWAY, after.motion)
            }
        }
    }

    @Test
    fun popcornStartsWithTheIntroAndKeepsEatingOverTime() {
        val clips = sequence(CharacterAnim.SETTLE_TV, full, 40)
        assertEquals("intro", clips.first().tag)
        assertTrue(clips.count { it.tag == "eat" } >= 3)
    }

    @Test
    fun idleNeverDoesTwoSpecialMovesInARow() {
        for (seed in 1..30) {
            sequence(CharacterAnim.IDLE, full, 60, seed).zipWithNext().forEach { (a, b) ->
                if (a.tag != "rest") assertEquals("rest", b.tag)
            }
        }
    }

    @Test
    fun idleUsesWavesAndYawnsOnlyIfTheCharacterHasThem() {
        val with = (1..20).flatMap { sequence(CharacterAnim.IDLE, full, 60, it) }
        assertTrue(with.any { it.tag == "wave" })
        assertTrue(with.any { it.tag == "yawn" })
        assertTrue(with.any { it.tag == "blink" })
        val without = (1..20).flatMap { sequence(CharacterAnim.IDLE, noExtras, 60, it) }
        assertTrue(without.none { it.anim == CharacterAnim.WAVE || it.anim == CharacterAnim.YAWN })
    }

    @Test
    fun theSameSeedGivesTheSameBehaviour() {
        assertEquals(sequence(CharacterAnim.IDLE, full, 30, 7), sequence(CharacterAnim.IDLE, full, 30, 7))
        assertNotEquals(sequence(CharacterAnim.IDLE, full, 30, 7), sequence(CharacterAnim.IDLE, full, 30, 8))
    }

    @Test
    fun playerWalksThroughClipsAndRepeatsHeldOnes() {
        val player = ClipPlayer(CharacterAnim.SETTLE_TV, full, Random(3))
        assertEquals("intro", player.clip.tag)
        assertEquals(CharacterAnim.SETTLE_TV to 1, player.frame())
        player.advance(500)
        assertEquals(CharacterAnim.SETTLE_TV to 2, player.frame())
        player.advance(500) // intro (2 x 500 ms) is over
        assertNotEquals("intro", player.clip.tag)
        // A long advance rolls through many clips without getting stuck.
        repeat(200) { player.advance(250) }
        assertTrue(player.frame().second in 1..CharacterAnim.SETTLE_TV.frames)
    }

    @Test
    fun walkingHoldsAStandingPoseAndWaddles() {
        val player = ClipPlayer(CharacterAnim.IDLE, full, Random(5))
        player.walking = true
        val before = player.clip
        player.advance(60_000)
        assertEquals(before, player.clip) // the clip timeline is paused while walking
        assertEquals(CharacterAnim.IDLE to 1, player.frame())
        assertEquals(Motion.WADDLE, player.motion)
        player.walking = false
        assertNotEquals(Motion.WADDLE, player.motion)
    }
}
