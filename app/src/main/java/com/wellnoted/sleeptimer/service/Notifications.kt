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
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.sleep.AlarmEntry
import com.wellnoted.sleeptimer.timer.TimerState
import com.wellnoted.sleeptimer.ui.MainActivity
import java.util.Date

object Notifications {
    const val TIMER_ID = 1
    private const val LOCK_FAILED_ID = 2
    const val TRACKING_ID = 3
    const val WAKE_ID = 4
    private const val WAKE_FALLBACK_ID = 5
    private const val UPCOMING_ID = 6

    private const val CHANNEL_TIMER = "timer"
    private const val CHANNEL_ALERTS = "alerts"
    private const val CHANNEL_TRACKING = "tracking"
    private const val CHANNEL_WAKE = "wake"
    private const val CHANNEL_UPCOMING = "upcoming"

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
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TRACKING, context.getString(R.string.channel_tracking), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_tracking_description)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_UPCOMING, context.getString(R.string.channel_upcoming), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_upcoming_description)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        // The alarm service plays the tone itself (on the alarm stream), so the channel stays silent.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WAKE, context.getString(R.string.channel_wake), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_wake_description)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    /** Shown while a sleep session is open. [startedAt] is null only for the placeholder shown while stopping. */
    fun tracking(context: Context, startedAt: Long?): Notification {
        val title = if (startedAt != null) {
            context.getString(
                R.string.tracking_asleep_for,
                com.wellnoted.sleeptimer.sleep.SleepMath.formatDuration(maxOf(0L, System.currentTimeMillis() - startedAt)),
            )
        } else {
            context.getString(R.string.tracking_title)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_TRACKING)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.tracking_text))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            // The lock screen shows the counter too (private visibility would otherwise hide it).
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_TRACKING)
                    .setSmallIcon(R.drawable.ic_stat_moon)
                    .setContentTitle(title)
                    .apply { if (startedAt != null) setWhen(startedAt).setShowWhen(true).setUsesChronometer(true) }
                    .build(),
            )
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (startedAt != null) {
            builder.setWhen(startedAt).setShowWhen(true).setUsesChronometer(true)
                .addAction(
                    0,
                    context.getString(R.string.action_im_up),
                    PendingIntent.getService(
                        context,
                        3,
                        Intent(context, SleepTrackingService::class.java).setAction(SleepTrackingService.ACTION_WAKE),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
        }
        return builder.build()
    }

    /** "Alarm at 7:00 in 10 minutes", with Skip, and "I'm up" while a sleep session is open. */
    fun showUpcoming(context: Context, entry: AlarmEntry, trigger: Long) {
        if (!canPost(context)) return
        val at = DateFormat.getTimeFormat(context).format(Date(trigger))
        val sleeping = SleepStore.get(context).active != null
        val builder = NotificationCompat.Builder(context, CHANNEL_UPCOMING)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.upcoming_title, at))
            .setContentText(entry.label.ifBlank { context.getString(R.string.upcoming_text) })
            .setContentIntent(openApp(context))
            .setWhen(trigger)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter(maxOf(1_000L, trigger - System.currentTimeMillis()))
            .addAction(0, context.getString(R.string.action_skip_alarm), upcomingAction(context, UpcomingAlarmReceiver.ACTION_SKIP, entry.id, trigger, 10))
        if (sleeping) {
            builder.addAction(0, context.getString(R.string.action_im_up_skip), upcomingAction(context, UpcomingAlarmReceiver.ACTION_IM_UP, entry.id, trigger, 11))
        }
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(UPCOMING_ID, builder.build())
    }

    fun cancelUpcoming(context: Context) {
        NotificationManagerCompat.from(context).cancel(UPCOMING_ID)
    }

    private fun upcomingAction(context: Context, action: String, alarmId: Long, trigger: Long, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, UpcomingAlarmReceiver::class.java)
                .setAction(action)
                .putExtra(WakeAlarm.EXTRA_ALARM_ID, alarmId)
                .putExtra(WakeAlarm.EXTRA_TRIGGER, trigger),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun cancelTracking(context: Context) {
        NotificationManagerCompat.from(context).cancel(TRACKING_ID)
    }

    /** The ringing alarm, with snooze and dismiss. */
    fun wakeAlarm(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_WAKE)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.wake_title))
            .setContentText(context.getString(R.string.wake_text))
            .setContentIntent(openApp(context))
            .setFullScreenIntent(openApp(context), true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, context.getString(R.string.action_snooze), wakeIntent(context, WakeAlarmService.ACTION_SNOOZE, 4))
            .addAction(0, context.getString(R.string.action_dismiss), wakeIntent(context, WakeAlarmService.ACTION_DISMISS, 5))
            .build()

    /** If the alarm service couldn't start, at least show something the user can act on. */
    fun showWakeAlarmFallback(context: Context) {
        if (!canPost(context)) return
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(WAKE_FALLBACK_ID, wakeAlarm(context))
    }

    private fun wakeIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            WakeAlarmService.intent(context, action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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
