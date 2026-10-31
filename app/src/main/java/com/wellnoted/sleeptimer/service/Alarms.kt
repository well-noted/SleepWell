package com.wellnoted.sleeptimer.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wellnoted.sleeptimer.timer.TimerState

/**
 * Backup wake-ups at the fade start and the end. The foreground service normally handles both
 * itself; these alarms restart it on time if the system killed the process in the meantime.
 */
object Alarms {
    private const val REQUEST_FADE = 1
    private const val REQUEST_END = 2

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun schedule(context: Context, timer: TimerState.Running) {
        if (timer.fadeStartAt < timer.endAt) set(context, REQUEST_FADE, timer.fadeStartAt) else cancel(context, REQUEST_FADE)
        set(context, REQUEST_END, timer.endAt)
    }

    fun cancel(context: Context) {
        cancel(context, REQUEST_FADE)
        cancel(context, REQUEST_END)
    }

    private fun set(context: Context, requestCode: Int, atMs: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context, requestCode)
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        } else {
            // Without the exact-alarm permission Android may delay this by several minutes in Doze.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    private fun cancel(context: Context, requestCode: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context, requestCode))
    }

    private fun pendingIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
