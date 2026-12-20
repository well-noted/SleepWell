package com.wellnoted.sleeptimer.ui

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.overlay.AppVisibility
import com.wellnoted.sleeptimer.theme.ColorMath
import com.wellnoted.sleeptimer.service.SleepTimerService
import com.wellnoted.sleeptimer.service.WakeAlarmService
import com.wellnoted.sleeptimer.timer.TimerState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by TimerStore.get(this).settings.collectAsStateWithLifecycle()
            val palette = settings.palette
            // Keep the status and navigation bar icons readable on light as well as dark backgrounds.
            val darkBackground = ColorMath.isDark(palette.background)
            DisposableEffect(darkBackground) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkBackground) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (darkBackground) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
                onDispose {}
            }
            SleepWellTheme(palette) { App() }
        }
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.onActivityStarted()
    }

    override fun onStop() {
        AppVisibility.onActivityStopped()
        super.onStop()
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
    var screen by rememberSaveable { mutableStateOf("timer") }

    // The lock switch turns itself on when the user comes back having granted the permission.
    LaunchedEffect(status.lockService) {
        if (status.lockService && store.lockEnablePending) {
            store.lockEnablePending = false
            store.updateSettings { it.copy(lockEnabled = true) }
        }
    }

    val ringing by WakeAlarmService.ringing.collectAsStateWithLifecycle()
    val activity = context as? ComponentActivity
    // While the alarm rings, show over the lock screen and light the screen up.
    LaunchedEffect(ringing) {
        activity?.setShowWhenLocked(ringing)
        activity?.setTurnScreenOn(ringing)
    }
    if (ringing) {
        AlarmRingingScreen(store)
        return
    }

    FirstRunSetup(store)

    when {
        screen == "settings" -> {
            BackHandler { screen = "timer" }
            SettingsScreen(store = store, status = status, onBack = { screen = "timer" }, onOpenAlarms = { screen = "alarms" })
        }
        screen == "alarms" -> {
            BackHandler { screen = "settings" }
            AlarmsScreen(onBack = { screen = "settings" })
        }
        screen == "stats" -> {
            BackHandler { screen = "timer" }
            SleepStatsScreen(onBack = { screen = "timer" }, onOpenNight = { screen = "night:$it" })
        }
        screen.startsWith("night:") -> {
            BackHandler { screen = "stats" }
            NightDetailScreen(sessionId = screen.removePrefix("night:").toLong(), onBack = { screen = "stats" })
        }
        else -> TimerScreen(store = store, status = status, onOpenSettings = { screen = "settings" }, onOpenStats = { screen = "stats" })
    }
}
