package com.wellnoted.sleeptimer.service

import android.app.NotificationManager
import android.app.Service
import android.os.Handler
import android.os.Looper
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.sleep.WakeSource

/**
 * Keeps a quiet notification up while a sleep session is open and counts the times the phone is
 * unlocked. That is the only signal it records; it does not use the microphone or any sensors.
 */
class SleepTrackingService : Service() {
    private lateinit var store: SleepStore
    private var registered = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT) store.recordPickup(System.currentTimeMillis())
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = SleepStore.get(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_WAKE) {
            SleepTracker.endSession(this, WakeSource.MANUAL, skipUpcomingAlarm = true)
            stopSelf()
            return START_NOT_STICKY
        }
        val session = store.active
        // Started with startForegroundService, so go foreground even if there is nothing to track.
        goForeground(session?.startedAt)
        if (session == null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!registered) {
            ContextCompat.registerReceiver(
                this,
                unlockReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            registered = true
        }
        handler.removeCallbacks(refresh)
        handler.postDelayed(refresh, 60_000L)
        return START_STICKY
    }

    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            val startedAt = store.active?.startedAt ?: return
            getSystemService(NotificationManager::class.java)
                ?.notify(Notifications.TRACKING_ID, Notifications.tracking(this@SleepTrackingService, startedAt))
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        if (registered) runCatching { unregisterReceiver(unlockReceiver) }
        registered = false
        super.onDestroy()
    }

    private fun goForeground(startedAt: Long?) {
        val notification = Notifications.tracking(this, startedAt)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(Notifications.TRACKING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(Notifications.TRACKING_ID, notification)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Couldn't enter the foreground", e)
        }
    }

    companion object {
        private const val TAG = "SleepTrackingService"
        const val ACTION_WAKE = "com.wellnoted.sleeptimer.action.WAKE"
    }
}
