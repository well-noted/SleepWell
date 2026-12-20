package com.wellnoted.sleeptimer.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.lock.LockAccessibilityService
import com.wellnoted.sleeptimer.timer.TimerState

/** Fired by [Alarms]; hands control back to the service, which recomputes from the stored end time. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = TimerStore.get(context)
        val timer = store.timer.value as? TimerState.Running ?: return
        try {
            SleepTimerService.resume(context)
        } catch (e: IllegalStateException) {
            // Android refused to start the foreground service (possible if the exact-alarm
            // permission is off). If the timer is due, stop playback without the fade.
            Log.w("AlarmReceiver", "Couldn't start the timer service", e)
            if (System.currentTimeMillis() >= timer.endAt) stopWithoutService(context, store, timer)
        }
    }

    private fun stopWithoutService(context: Context, store: TimerStore, timer: TimerState.Running) {
        PlaybackStopper.sendPauseKey(context.getSystemService(AudioManager::class.java))
        if (store.settings.value.lockEnabled && !LockAccessibilityService.lockScreen()) {
            Notifications.showLockFailed(context)
        }
        store.setTimer(TimerState.Idle)
        SleepTracker.onTimerEnded(context, timer)
        Alarms.cancel(context)
        Notifications.cancelTimer(context)
    }
}
