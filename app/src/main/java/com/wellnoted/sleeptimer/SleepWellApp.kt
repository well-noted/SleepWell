package com.wellnoted.sleeptimer

import android.app.Application
import com.wellnoted.sleeptimer.overlay.CompanionOverlay
import com.wellnoted.sleeptimer.service.Notifications
import com.wellnoted.sleeptimer.service.WakeAlarm

class SleepWellApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        // Snoozes have their own slot, so re-booking the regular schedule on every start is safe.
        WakeAlarm.sync(this)
        CompanionOverlay.start(this)
    }
}
