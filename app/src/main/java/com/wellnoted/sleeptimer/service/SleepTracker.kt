package com.wellnoted.sleeptimer.service

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.sleep.SleepSession
import com.wellnoted.sleeptimer.sleep.WakeSource
import com.wellnoted.sleeptimer.timer.TimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Entry points for sleep tracking. A session starts when the sleep timer ends and finishes when
 * the user wakes (alarm dismissed, "I'm up" in the notification, or the character tapped).
 * Does nothing unless the user turned tracking on.
 */
object SleepTracker {
    private const val TAG = "SleepTracker"

    /** How long the character celebrates after the user wakes. */
    const val CELEBRATE_MS = 60_000L

    /** An alarm due within this long of the user saying they are up is skipped. */
    const val SKIP_WINDOW_MS = 3 * 60 * 60_000L

    private val _celebrateUntil = MutableStateFlow(0L)

    /** Wall-clock time until which the character should show its awake celebration. */
    val celebrateUntil: StateFlow<Long> = _celebrateUntil.asStateFlow()

    /** Called by the timer service when a countdown finishes naturally. */
    fun onTimerEnded(context: Context, timer: TimerState.Running?) {
        if (!TimerStore.get(context).settings.value.trackingEnabled) return
        val store = SleepStore.get(context)
        val now = System.currentTimeMillis()
        store.closeStale(now)
        val minutes = timer?.let { ((it.endAt - it.startedAt) / 60_000L).toInt().coerceAtLeast(1) }
        store.begin(now, minutes)
        startService(context)
    }

    /**
     * Ends the open session, if any. Safe to call when none is open. With [skipUpcomingAlarm], a wake-up alarm
     * due within [SKIP_WINDOW_MS] is skipped too: if you are up and say so, it should not ring at you.
     */
    fun endSession(context: Context, source: WakeSource, skipUpcomingAlarm: Boolean = false): SleepSession? {
        val ended = SleepStore.get(context).end(System.currentTimeMillis(), source)
        context.stopService(Intent(context, SleepTrackingService::class.java))
        Notifications.cancelTracking(context)
        if (ended != null) {
            _celebrateUntil.value = System.currentTimeMillis() + CELEBRATE_MS
            if (skipUpcomingAlarm) {
                WakeAlarm.skipNextWithin(context, SKIP_WINDOW_MS)?.let { (_, at) ->
                    val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(context.applicationContext, context.getString(R.string.alarm_skipped_toast, time), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        return ended
    }

    /** After a reboot or app update: close forgotten sessions and carry on tracking the current one. */
    fun resume(context: Context) {
        val store = SleepStore.get(context)
        store.closeStale(System.currentTimeMillis())
        if (store.active != null && TimerStore.get(context).settings.value.trackingEnabled) startService(context)
    }

    /** Turning tracking off mid-session closes it rather than leaving a notification behind. */
    fun onTrackingDisabled(context: Context) {
        if (SleepStore.get(context).active != null) endSession(context, WakeSource.MANUAL)
    }

    private fun startService(context: Context) {
        try {
            ContextCompat.startForegroundService(context, Intent(context, SleepTrackingService::class.java))
        } catch (e: RuntimeException) {
            // The session is still recorded; only the pickup counting is lost.
            Log.w(TAG, "Couldn't start the tracking service", e)
        }
    }
}
