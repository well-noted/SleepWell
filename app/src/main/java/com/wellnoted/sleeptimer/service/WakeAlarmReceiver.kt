package com.wellnoted.sleeptimer.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.wellnoted.sleeptimer.data.AlarmStore

/** Fired when an alarm (or a snooze) is due: starts the ringing service, then books whatever comes next. */
class WakeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(WakeAlarm.EXTRA_ALARM_ID, -1L)
        val trigger = intent.getLongExtra(WakeAlarm.EXTRA_TRIGGER, 0L)
        val isSnooze = intent.getBooleanExtra(WakeAlarm.EXTRA_SNOOZE, false)
        val store = AlarmStore.get(context)
        val entry = store.get(id)

        val skipped = !isSnooze && entry != null && entry.skippedTrigger == trigger
        val shouldRing = isSnooze || (entry != null && entry.enabled && !skipped)
        if (shouldRing) {
            try {
                WakeAlarmService.ring(context, id)
            } catch (e: RuntimeException) {
                Log.w("WakeAlarmReceiver", "Couldn't start the alarm service", e)
                Notifications.showWakeAlarmFallback(context)
            }
        }
        // A one-time alarm has done its job.
        if (!isSnooze && entry != null && !entry.repeats) store.change(id) { it.copy(enabled = false) }

        Notifications.cancelUpcoming(context)
        WakeAlarm.sync(context)
    }
}
