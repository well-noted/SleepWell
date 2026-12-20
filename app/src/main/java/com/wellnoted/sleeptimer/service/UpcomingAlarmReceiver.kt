package com.wellnoted.sleeptimer.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wellnoted.sleeptimer.data.AlarmStore
import com.wellnoted.sleeptimer.sleep.AlarmSchedule
import com.wellnoted.sleeptimer.sleep.WakeSource
import java.time.ZoneId

/**
 * Handles the "alarm in 10 minutes" notification: shows it when it is time, and its two buttons:
 * Skip (stay in bed, no alarm today) and I'm up (end the sleep session and skip the alarm).
 */
class UpcomingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(WakeAlarm.EXTRA_ALARM_ID, -1L)
        val trigger = intent.getLongExtra(WakeAlarm.EXTRA_TRIGGER, 0L)
        when (intent.action) {
            ACTION_SKIP -> WakeAlarm.skip(context, id, trigger)
            ACTION_IM_UP -> {
                SleepTracker.endSession(context, WakeSource.MANUAL)
                WakeAlarm.skip(context, id, trigger)
            }
            else -> {
                val entry = AlarmStore.get(context).get(id)
                // Only show it if that ring is still going to happen (it may have been edited or skipped since).
                if (entry != null && AlarmSchedule.nextTrigger(entry, System.currentTimeMillis(), ZoneId.systemDefault()) == trigger) {
                    Notifications.showUpcoming(context, entry, trigger)
                } else {
                    WakeAlarm.sync(context)
                }
            }
        }
    }

    companion object {
        const val ACTION_SKIP = "com.wellnoted.sleeptimer.action.SKIP_ALARM"
        const val ACTION_IM_UP = "com.wellnoted.sleeptimer.action.IM_UP_SKIP_ALARM"
    }
}
