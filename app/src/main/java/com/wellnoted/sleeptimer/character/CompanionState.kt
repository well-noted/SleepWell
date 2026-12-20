package com.wellnoted.sleeptimer.character

import com.wellnoted.sleeptimer.data.Settings
import com.wellnoted.sleeptimer.timer.TimerState

/** Works out which character and animation to show, so the in-app companion and the overlay always agree. */
object CompanionState {
    fun resolve(
        settings: Settings,
        timer: TimerState.Running?,
        sleeping: Boolean,
        ringing: Boolean,
        awakeCelebration: Boolean,
        now: Long,
    ): Pair<CharacterPack, CharacterAnim>? {
        val pack = CharacterPacks.byId(settings.characterId) ?: return null
        val state = CharacterContext(
            timerRunning = timer != null,
            timerStartedAt = timer?.startedAt ?: 0,
            timerEndAt = timer?.endAt ?: 0,
            sleeping = sleeping,
            alarmRinging = ringing,
            awakeCelebration = awakeCelebration,
        )
        val anim = pack.animFor(CharacterLogic.resting(state, now)) ?: return null
        return pack to anim
    }
}
