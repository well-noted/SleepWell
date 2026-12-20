package com.wellnoted.sleeptimer.character

/**
 * A selectable character. Its frames are drawables named `char_<id>_<anim>_<nn>` (see
 * [CharacterLogic.frameName]), so adding a character is: drop in the images, add an entry to
 * [CharacterPacks.all]. A pack may be missing some animations; [CharacterPack.animFor] falls
 * back so the app never asks for a frame that doesn't exist.
 */
data class CharacterPack(
    val id: String,
    val displayName: String,
    val animations: Set<CharacterAnim> = CharacterAnim.entries.toSet(),
) {
    /** [wanted] if this pack has it, else the closest animation it does have, else null (show nothing). */
    fun animFor(wanted: CharacterAnim): CharacterAnim? = when {
        wanted in animations -> wanted
        wanted == CharacterAnim.SETTLE_TV && CharacterAnim.SETTLE_HEADPHONES in animations -> CharacterAnim.SETTLE_HEADPHONES
        wanted == CharacterAnim.SETTLE_HEADPHONES && CharacterAnim.SETTLE_TV in animations -> CharacterAnim.SETTLE_TV
        wanted == CharacterAnim.ALARM_WAKE && CharacterAnim.WAKE_GENTLE in animations -> CharacterAnim.WAKE_GENTLE
        wanted == CharacterAnim.JUMP_ROPE && CharacterAnim.WAVE in animations -> CharacterAnim.WAVE
        wanted == CharacterAnim.YAWN && CharacterAnim.WAVE in animations -> CharacterAnim.WAVE
        wanted == CharacterAnim.IDLE -> null
        else -> CharacterAnim.IDLE.takeIf { it in animations }
    }
}

object CharacterPacks {
    private val every = CharacterAnim.entries.toSet()

    /**
     * Registered characters, in the order the picker shows them. Each lists only the animations whose
     * frames are all present (tools/pack_character.py prints them); anything missing falls back to a
     * similar animation or to idle.
     */
    val all: List<CharacterPack> = listOf(
        CharacterPack(id = "pillo", displayName = "Pillo", animations = every),
        CharacterPack(id = "wisp", displayName = "Wispy", animations = every),
        CharacterPack(id = "cloudpup", displayName = "Puff", animations = every - CharacterAnim.ALARM_WAKE),
        CharacterPack(
            id = "owl",
            displayName = "Hoot",
            animations = setOf(
                CharacterAnim.IDLE, CharacterAnim.WAVE, CharacterAnim.YAWN, CharacterAnim.SETTLE_TV,
                CharacterAnim.ASLEEP, CharacterAnim.WAKE_GENTLE, CharacterAnim.ALARM_WAKE, CharacterAnim.STOP_TIMER,
            ),
        ),
        CharacterPack(
            id = "star",
            displayName = "Twinkle",
            animations = setOf(
                CharacterAnim.IDLE, CharacterAnim.WAVE, CharacterAnim.YAWN, CharacterAnim.SETTLE_TV, CharacterAnim.SETTLE_HEADPHONES,
                CharacterAnim.WINDDOWN, CharacterAnim.JUMP_ROPE, CharacterAnim.TAP, CharacterAnim.STOP_TIMER,
            ),
        ),
        CharacterPack(
            id = "moon",
            displayName = "Moony",
            animations = setOf(
                // Popcorn and jump rope are left out: Gemini drew them with stray fragments and at a smaller scale.
                CharacterAnim.IDLE, CharacterAnim.YAWN, CharacterAnim.SETTLE_HEADPHONES,
                CharacterAnim.WINDDOWN, CharacterAnim.TAP,
            ),
        ),
    )

    /** The pack for a saved id; an unknown or empty id gives the first one, or null if none exist yet. */
    fun byId(id: String): CharacterPack? = all.firstOrNull { it.id == id } ?: all.firstOrNull()
}
