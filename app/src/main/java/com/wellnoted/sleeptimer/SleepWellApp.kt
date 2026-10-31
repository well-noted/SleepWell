package com.wellnoted.sleeptimer

import android.app.Application
import com.wellnoted.sleeptimer.service.Notifications

class SleepWellApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}
