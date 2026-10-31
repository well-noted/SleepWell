package com.wellnoted.sleeptimer.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.timer.TimerState
import com.wellnoted.sleeptimer.ui.MainActivity
import java.util.Date

object Notifications {
    const val TIMER_ID = 1
    private const val LOCK_FAILED_ID = 2

    private const val CHANNEL_TIMER = "timer"
    private const val CHANNEL_ALERTS = "alerts"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        // Default importance (not low) so One UI shows it on the lock screen; no sound or vibration.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER, context.getString(R.string.channel_timer), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_timer_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_alerts_description)
                setSound(null, null)
                enableVibration(false)
            },
        )
    }

    /** The ongoing countdown. [timer] is null only for the brief placeholder shown while shutting down. */
    fun timer(context: Context, timer: TimerState.Running?): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (timer != null) {
            val endsAt = DateFormat.getTimeFormat(context).format(Date(timer.endAt))
            builder
                .setContentText(context.getString(R.string.notification_ends_at, endsAt))
                // The system renders the countdown itself, so nothing has to update the notification each second.
                .setWhen(timer.endAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .addAction(0, context.getString(R.string.action_extend), serviceIntent(context, SleepTimerService.ACTION_EXTEND, 1))
                .addAction(0, context.getString(R.string.action_stop), serviceIntent(context, SleepTimerService.ACTION_STOP, 2))
        }
        return builder.build()
    }

    fun showLockFailed(context: Context) {
        if (!canPost(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.lock_failed_title))
            .setContentText(context.getString(R.string.lock_failed_text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.lock_failed_text)))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(LOCK_FAILED_ID, n)
    }

    fun cancelTimer(context: Context) {
        NotificationManagerCompat.from(context).cancel(TIMER_ID)
    }

    private fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    // Plain startService is fine here: the app has a running foreground service whenever these actions are visible.
    private fun serviceIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            SleepTimerService.intent(context, action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
