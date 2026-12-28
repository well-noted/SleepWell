package com.wellnoted.sleeptimer.character

/**
 * The SleepWise character's animations. [frames] must match the number of images generated for
 * each animation (see docs/character-art-prompts.md); [loops] says whether it repeats or plays
 * once and then hands back to whatever [CharacterLogic.resting] says.
 */
enum class CharacterAnim(val key: String, val frames: Int, val loops: Boolean, val loopFrom: Int = 1) {
    IDLE("idle", 2, true),
    WAVE("wave", 4, false),
    YAWN("yawn", 4, false),
    SETTLE_TV("settle_tv", 6, true, loopFrom = 2), // frame 1 is a one-time intro
    SETTLE_HEADPHONES("settle_headphones", 5, true, loopFrom = 3),
    WINDDOWN("winddown", 6, false),
    ASLEEP("asleep", 4, true),
    WAKE_GENTLE("wake_gentle", 5, false),
    ALARM_WAKE("alarm_wake", 3, false),
    JUMP_ROPE("jump_rope", 6, true),
    TAP("tap", 3, false),
    STOP_TIMER("stop_timer", 3, false),
}

/** What the app knows right now; everything the character's resting pose depends on. */
data class CharacterContext(
    val timerRunning: Boolean,
    val timerStartedAt: Long = 0,
    val timerEndAt: Long = 0,
    /** A sleep-tracking session is open: the timer ended and nobody has woken up yet. */
    val sleeping: Boolean = false,
    val alarmRinging: Boolean = false,
    /** Set when the user woke up (alarm or tap) a moment ago, so the character celebrates. */
    val awakeCelebration: Boolean = false,
)

/** One-off things that happen, which trigger an animation that plays once. */
enum class CharacterEvent { APP_OPENED, TAPPED, TIMER_STARTED, TIMER_STOPPED, WOKEN_BY_TAP }

object CharacterLogic {
    /** The wind-down starts this long before the end, but never earlier than a fifth of the timer. */
    private const val WINDDOWN_MAX_MS = 10 * 60_000L
    private const val WINDDOWN_MIN_MS = 60_000L
    private const val WINDDOWN_FRACTION = 0.2

    /** Opening the app between these local hours gets a yawn instead of a wave. */
    private const val NIGHT_START_HOUR = 21
    private const val NIGHT_END_HOUR = 5

    fun windDownMs(totalMs: Long): Long =
        (totalMs * WINDDOWN_FRACTION).toLong().coerceIn(WINDDOWN_MIN_MS, WINDDOWN_MAX_MS).coerceAtMost(totalMs)

    /** The looping state the character returns to when no one-shot animation is playing. */
    fun resting(c: CharacterContext, now: Long): CharacterAnim = when {
        c.alarmRinging -> CharacterAnim.ALARM_WAKE
        c.sleeping -> CharacterAnim.ASLEEP
        c.awakeCelebration -> CharacterAnim.JUMP_ROPE
        c.timerRunning -> {
            val total = c.timerEndAt - c.timerStartedAt
            val remaining = c.timerEndAt - now
            if (remaining <= windDownMs(total)) CharacterAnim.WINDDOWN else settleVariant(c.timerStartedAt)
        }
        else -> CharacterAnim.IDLE
    }

    /**
     * The one-shot animation for [event], or null for none. While sleeping or the alarm is ringing
     * the character stays in its resting state except when woken by a tap.
     */
    fun reaction(event: CharacterEvent, c: CharacterContext, hourOfDay: Int): CharacterAnim? = when (event) {
        CharacterEvent.WOKEN_BY_TAP -> CharacterAnim.WAKE_GENTLE
        CharacterEvent.APP_OPENED -> when {
            c.sleeping || c.alarmRinging || c.timerRunning -> null
            hourOfDay >= NIGHT_START_HOUR || hourOfDay < NIGHT_END_HOUR -> CharacterAnim.YAWN
            else -> CharacterAnim.WAVE
        }
        CharacterEvent.TAPPED -> if (c.sleeping || c.alarmRinging) null else CharacterAnim.TAP
        CharacterEvent.TIMER_STARTED -> null // the resting state (settle) takes over directly
        CharacterEvent.TIMER_STOPPED -> CharacterAnim.STOP_TIMER
    }

    /** Alternates between the TV and headphones from timer to timer without needing stored state. */
    fun settleVariant(timerStartedAt: Long): CharacterAnim =
        if ((timerStartedAt / 1000) % 2 == 0L) CharacterAnim.SETTLE_TV else CharacterAnim.SETTLE_HEADPHONES

    /** How long each frame of [anim] is shown at normal speed. */
    fun frameDurationMs(anim: CharacterAnim): Long = when (anim) {
        CharacterAnim.IDLE -> 900
        CharacterAnim.ASLEEP -> 1000
        CharacterAnim.WINDDOWN -> 550
        CharacterAnim.SETTLE_TV, CharacterAnim.SETTLE_HEADPHONES -> 500
        CharacterAnim.JUMP_ROPE -> 120
        CharacterAnim.WAVE, CharacterAnim.YAWN, CharacterAnim.TAP, CharacterAnim.STOP_TIMER -> 260
        CharacterAnim.WAKE_GENTLE, CharacterAnim.ALARM_WAKE -> 320
    }

    /**
     * Where a looping animation is once [position] has run past its [size] images: back inside
     * [loopStart] until [size], however many loops were missed (for example while the app was in the background).
     */
    fun wrapLoop(position: Float, size: Int, loopStart: Int): Float =
        loopStart + (position - size) % (size - loopStart)

    /** Length of one breathing cycle for [anim], or null if it shouldn't breathe (it is already moving a lot). */
    fun breathPeriodMs(anim: CharacterAnim): Long? = when (anim) {
        CharacterAnim.IDLE -> 3600
        CharacterAnim.ASLEEP -> 5000
        CharacterAnim.SETTLE_TV, CharacterAnim.SETTLE_HEADPHONES -> 4200
        CharacterAnim.WINDDOWN -> 4600
        else -> null
    }

    /** Name of generated in-between [k] (1-based) that follows [frame]: e.g. `char_pillo_idle_01_t1`. */
    fun tweenFrameName(packId: String, anim: CharacterAnim, frame: Int, k: Int): String =
        frameName(packId, anim, frame) + "_t$k"

    /** Drawable resource name for a frame, 1-based: e.g. `char_moony_wave_01`. */
    fun frameName(packId: String, anim: CharacterAnim, frame: Int): String =
        "char_%s_%s_%02d".format(packId, anim.key, frame)
}
