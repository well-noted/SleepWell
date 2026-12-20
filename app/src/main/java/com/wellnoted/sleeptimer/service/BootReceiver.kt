package com.wellnoted.sleeptimer.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms don't survive a reboot or an app update, so book the wake-up alarm again and resume tracking. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                WakeAlarm.sync(context)
                SleepTracker.resume(context)
            }
        }
    }
}
