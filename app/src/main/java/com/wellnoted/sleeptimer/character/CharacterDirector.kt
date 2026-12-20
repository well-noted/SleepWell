package com.wellnoted.sleeptimer.character

import kotlin.random.Random

/** Procedural movement layered on top of the frames, since the artwork has no walking or kicking frames. */
enum class Motion { NONE, BREATHE, SWAY, WADDLE }

/**
 * One short piece of behaviour: play [frames] (1-based frames of [anim], in this order) at [frameMs] each.
 * With [holdMs] > 0 the sequence repeats until that much time has passed; otherwise it plays once.
 * [tag] names the clip so the director can decide what comes next.
 */
data class Clip(
    val anim: CharacterAnim,
    val frames: List<Int>,
    val frameMs: Long,
    val holdMs: Long = 0,
    val motion: Motion = Motion.NONE,
    val tag: String = "",
) {
    val durationMs: Long get() = if (holdMs > 0) holdMs else frames.size * frameMs
}

/**
 * Decides what a calm character does next, so it doesn't just run one loop forever. For example, while
 * settled in with popcorn it eats a piece, sways and kicks its feet for several seconds, then eats again.
 * Idle mixes resting, blinking, waving and yawning. Pure and seedable, so it is easy to test.
 */
object CharacterDirector {
    /** Animations that are driven by the director instead of playing as one fixed loop. */
    fun usesDirector(anim: CharacterAnim): Boolean =
        anim == CharacterAnim.IDLE || anim == CharacterAnim.SETTLE_TV || anim == CharacterAnim.SETTLE_HEADPHONES

    /** The first clip when [anim] begins: the intro for the settle animations, else a rest. */
    fun start(anim: CharacterAnim, pack: CharacterPack, random: Random): Clip = when (anim) {
        CharacterAnim.SETTLE_TV -> Clip(CharacterAnim.SETTLE_TV, listOf(1, 2), 500, tag = "intro")
        CharacterAnim.SETTLE_HEADPHONES -> Clip(CharacterAnim.SETTLE_HEADPHONES, listOf(1, 2), 550, tag = "intro")
        else -> rest(random)
    }

    fun next(anim: CharacterAnim, pack: CharacterPack, previous: Clip?, random: Random): Clip = when (anim) {
        CharacterAnim.IDLE -> idleNext(pack, previous, random)
        CharacterAnim.SETTLE_TV -> tvNext(previous, random)
        CharacterAnim.SETTLE_HEADPHONES -> headphonesNext(previous, random)
        else -> rest(random)
    }

    // ---- idle

    private fun rest(random: Random) =
        Clip(CharacterAnim.IDLE, listOf(1), 1000, holdMs = random.nextLong(3_000, 7_000), motion = Motion.BREATHE, tag = "rest")

    private fun idleNext(pack: CharacterPack, previous: Clip?, random: Random): Clip {
        // Never two special moves back to back; always settle down between them.
        if (previous != null && previous.tag != "rest") return rest(random)
        val options = buildList<Pair<Int, () -> Clip>> {
            add(45 to { rest(random) })
            add(25 to { Clip(CharacterAnim.IDLE, listOf(2), 170, motion = Motion.BREATHE, tag = "blink") })
            if (CharacterAnim.WAVE in pack.animations) {
                add(15 to { Clip(CharacterAnim.WAVE, listOf(1, 2, 3, 4, 3, 4, 2), 240, tag = "wave") })
            }
            if (CharacterAnim.YAWN in pack.animations) {
                add(10 to { Clip(CharacterAnim.YAWN, listOf(1, 2, 3, 4), 320, tag = "yawn") })
            }
        }
        return pick(options, random)()
    }

    // ---- popcorn

    private fun tvNext(previous: Clip?, random: Random): Clip {
        fun eat() = Clip(CharacterAnim.SETTLE_TV, listOf(4, 4, 5, 6), 420, motion = Motion.BREATHE, tag = "eat")
        fun sway(minMs: Long = 4_000, maxMs: Long = 9_000) =
            Clip(CharacterAnim.SETTLE_TV, listOf(2), 1000, holdMs = random.nextLong(minMs, maxMs), motion = Motion.SWAY, tag = "sway")
        fun remote() = Clip(CharacterAnim.SETTLE_TV, listOf(3), 1000, holdMs = random.nextLong(2_500, 4_500), motion = Motion.SWAY, tag = "remote")
        return when (previous?.tag) {
            "eat" -> sway() // after a piece, kick its feet and sway for a good while
            "sway" -> pick(listOf(60 to { eat() }, 20 to { remote() }, 20 to { sway() }), random)()
            "remote" -> pick(listOf(70 to { eat() }, 30 to { sway() }), random)()
            else -> sway(3_000, 5_000) // after the intro
        }
    }

    // ---- headphones

    private fun headphonesNext(previous: Clip?, random: Random): Clip {
        fun listen() = Clip(CharacterAnim.SETTLE_HEADPHONES, listOf(3, 4, 3, 5), 650, holdMs = random.nextLong(6_000, 12_000), motion = Motion.BREATHE, tag = "listen")
        fun rest() = Clip(CharacterAnim.SETTLE_HEADPHONES, listOf(3), 1000, holdMs = random.nextLong(2_500, 4_500), motion = Motion.SWAY, tag = "rest")
        return when (previous?.tag) {
            "listen" -> pick(listOf(50 to { rest() }, 50 to { listen() }), random)()
            "rest" -> listen()
            else -> listen()
        }
    }

    private fun <T> pick(options: List<Pair<Int, T>>, random: Random): T {
        var roll = random.nextInt(options.sumOf { it.first })
        for ((weight, item) in options) {
            if (roll < weight) return item
            roll -= weight
        }
        return options.last().second
    }
}

/**
 * Plays the director's clips one after another. Call [advance] with the elapsed time each frame and read
 * [frame], [clip] and [motion]. While [walking] it holds a standing pose and waddles instead.
 */
class ClipPlayer(private val baseAnim: CharacterAnim, private val pack: CharacterPack, private val random: Random) {
    var clip: Clip = CharacterDirector.start(baseAnim, pack, random)
        private set
    private var previous: Clip? = null
    private var elapsedMs = 0L

    /** True while the character is being moved around the screen. */
    var walking = false

    val motion: Motion get() = if (walking) Motion.WADDLE else clip.motion

    fun advance(dtMs: Long) {
        if (walking) return
        elapsedMs += dtMs
        var guard = 0
        while (elapsedMs >= clip.durationMs && guard++ < 8) {
            elapsedMs -= clip.durationMs
            previous = clip
            clip = CharacterDirector.next(baseAnim, pack, previous, random)
        }
    }

    /** The animation and 1-based frame to show right now. */
    fun frame(): Pair<CharacterAnim, Int> {
        if (walking) return baseAnim to 1
        val index = if (clip.holdMs > 0) {
            ((elapsedMs / clip.frameMs) % clip.frames.size).toInt()
        } else {
            (elapsedMs / clip.frameMs).toInt().coerceAtMost(clip.frames.size - 1)
        }
        return clip.anim to clip.frames[index]
    }
}
