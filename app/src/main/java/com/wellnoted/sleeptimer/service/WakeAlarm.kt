package com.wellnoted.sleeptimer.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.wellnoted.sleeptimer.data.AlarmStore
import com.wellnoted.sleeptimer.sleep.AlarmSchedule
import com.wellnoted.sleeptimer.sleep.WakeAlarmMath
import com.wellnoted.sleeptimer.ui.MainActivity
import java.time.ZoneId

/**
 * Books the next wake-up alarm, and the "coming up in 10 minutes" notification before it.
 *
 * Android shows only one alarm-clock alarm, so just the soonest enabled alarm is scheduled; after it
 * rings, [sync] books the next. Call [sync] whenever alarms change, after a reboot, and after any ring.
 * Snoozes use their own slot so they never disturb the regular schedule.
 */
object WakeAlarm {
    private const val TAG = "WakeAlarm"
    private const val REQUEST_WAKE = 3
    private const val REQUEST_UPCOMING = 6
    private const val REQUEST_SNOOZE = 7

    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_TRIGGER = "trigger"
    const val EXTRA_SNOOZE = "snooze"

    /** Makes what is scheduled match the stored alarms. */
    fun sync(context: Context) {
        val now = System.currentTimeMillis()
        val next = AlarmSchedule.nextAlarm(AlarmStore.get(context).alarms.value, now, ZoneId.systemDefault())
        if (next == null) {
            cancelSlot(context, REQUEST_WAKE, WakeAlarmReceiver::class.java)
            cancelSlot(context, REQUEST_UPCOMING, UpcomingAlarmReceiver::class.java)
            Notifications.cancelUpcoming(context)
            return
        }
        val (entry, trigger) = next
        scheduleClock(context, trigger, receiverIntent(context, REQUEST_WAKE, WakeAlarmReceiver::class.java, entry.id, trigger))

        val showAt = trigger - AlarmSchedule.UPCOMING_LEAD_MS
        if (showAt > now) {
            Notifications.cancelUpcoming(context)
            scheduleInexactSafe(context, showAt, receiverIntent(context, REQUEST_UPCOMING, UpcomingAlarmReceiver::class.java, entry.id, trigger))
        } else {
            // Already inside the last ten minutes (alarm just set, or phone just restarted).
            cancelSlot(context, REQUEST_UPCOMING, UpcomingAlarmReceiver::class.java)
            Notifications.showUpcoming(context, entry, trigger)
        }
    }

    /**
     * The user has finished sleeping: if the next alarm is within [windowMs], skip that ring (they are up before
     * it) and return the alarm and its time so the caller can say so. Returns null if nothing was skipped.
     */
    fun skipNextWithin(context: Context, windowMs: Long): Pair<com.wellnoted.sleeptimer.sleep.AlarmEntry, Long>? {
        val now = System.currentTimeMillis()
        val next = AlarmSchedule.nextAlarm(AlarmStore.get(context).alarms.value, now, ZoneId.systemDefault()) ?: return null
        if (next.second - now > windowMs) return null
        skip(context, next.first.id, next.second)
        return next
    }

    /** Skips the given ring (the user is already up): the alarm carries on from its next day. */
    fun skip(context: Context, alarmId: Long, trigger: Long) {
        AlarmStore.get(context).skip(alarmId, trigger)
        Notifications.cancelUpcoming(context)
        sync(context)
    }

    fun snooze(context: Context, alarmId: Long) {
        val at = WakeAlarmMath.snoozeTrigger(System.currentTimeMillis())
        val pi = receiverIntent(context, REQUEST_SNOOZE, WakeAlarmReceiver::class.java, alarmId, at, snooze = true)
        scheduleClock(context, at, pi)
    }

    fun cancelAll(context: Context) {
        cancelSlot(context, REQUEST_WAKE, WakeAlarmReceiver::class.java)
        cancelSlot(context, REQUEST_UPCOMING, UpcomingAlarmReceiver::class.java)
        cancelSlot(context, REQUEST_SNOOZE, WakeAlarmReceiver::class.java)
        Notifications.cancelUpcoming(context)
    }

    private fun scheduleClock(context: Context, atMs: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            val showApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, showApp), pi)
        } catch (e: SecurityException) {
            // Exact alarms not allowed: still ring, possibly a few minutes late.
            Log.w(TAG, "Exact alarm not permitted, falling back to an inexact one", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    private fun scheduleInexactSafe(context: Context, atMs: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    private fun cancelSlot(context: Context, request: Int, receiver: Class<*>) {
        val pi = PendingIntent.getBroadcast(
            context,
            request,
            Intent(context, receiver),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        context.getSystemService(AlarmManager::class.java).cancel(pi)
    }

    private fun receiverIntent(
        context: Context,
        request: Int,
        receiver: Class<*>,
        alarmId: Long,
        trigger: Long,
        snooze: Boolean = false,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        request,
        Intent(context, receiver)
            .putExtra(EXTRA_ALARM_ID, alarmId)
            .putExtra(EXTRA_TRIGGER, trigger)
            .putExtra(EXTRA_SNOOZE, snooze),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
