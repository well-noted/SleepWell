package com.wellnoted.sleeptimer.ui

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.service.SleepTimerService
import com.wellnoted.sleeptimer.timer.TimerState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SleepWellTheme { App() }
        }
    }

    override fun onResume() {
        super.onResume()
        reconcile()
    }

    /** Fixes up state left behind if the process or the phone restarted while a timer was set. */
    private fun reconcile() {
        if (SleepTimerService.isAlive) return
        val store = TimerStore.get(this)
        val timer = store.timer.value as? TimerState.Running
        if (timer != null && timer.endAt > System.currentTimeMillis()) {
            SleepTimerService.resume(this)
            return
        }
        if (timer != null) store.setTimer(TimerState.Idle)
        // A previous run couldn't confirm playback stopped and left the volume at 0.
        val volume = store.preFadeVolume
        if (volume >= 0) {
            runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0) }
            store.preFadeVolume = -1
        }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val store = TimerStore.get(context)
    val status = rememberSystemStatus()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // The lock switch turns itself on when the user comes back having granted the permission.
    LaunchedEffect(status.lockService) {
        if (status.lockService && store.lockEnablePending) {
            store.lockEnablePending = false
            store.updateSettings { it.copy(lockEnabled = true) }
        }
    }

    FirstRunSetup(store)

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(store = store, status = status, onBack = { showSettings = false })
    } else {
        TimerScreen(store = store, status = status, onOpenSettings = { showSettings = true })
    }
}
