package com.wellnoted.sleeptimer.data

import android.content.Context
import androidx.core.content.edit
import com.wellnoted.sleeptimer.timer.TimerMath
import com.wellnoted.sleeptimer.timer.TimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val lastMinutes: Int = TimerMath.DEFAULT_MINUTES,
    val fadeEnabled: Boolean = true,
    val fadeSeconds: Int = TimerMath.DEFAULT_FADE_SECONDS,
    val lockEnabled: Boolean = false,
) {
    val fadeMs: Long get() = if (fadeEnabled) fadeSeconds * 1000L else 0L
}

/** Process-wide store for settings and the running timer, backed by SharedPreferences. */
class TimerStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("sleepwell", Context.MODE_PRIVATE)

    private val _timer = MutableStateFlow(readTimer())
    val timer: StateFlow<TimerState> = _timer.asStateFlow()

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun setTimer(state: TimerState) {
        // commit() rather than apply(): the alarm path may read this from a fresh process moments later.
        prefs.edit(commit = true) {
            if (state is TimerState.Running) {
                putLong(KEY_STARTED_AT, state.startedAt)
                putLong(KEY_END_AT, state.endAt)
                putLong(KEY_FADE_MS, state.fadeMs)
            } else {
                remove(KEY_STARTED_AT)
                remove(KEY_END_AT)
                remove(KEY_FADE_MS)
            }
        }
        _timer.value = state
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(_settings.value).let {
            it.copy(
                lastMinutes = TimerMath.clampMinutes(it.lastMinutes),
                fadeSeconds = it.fadeSeconds.coerceIn(TimerMath.MIN_FADE_SECONDS, TimerMath.MAX_FADE_SECONDS),
            )
        }
        prefs.edit {
            putInt(KEY_LAST_MINUTES, s.lastMinutes)
            putBoolean(KEY_FADE_ENABLED, s.fadeEnabled)
            putInt(KEY_FADE_SECONDS, s.fadeSeconds)
            putBoolean(KEY_LOCK_ENABLED, s.lockEnabled)
        }
        _settings.value = s
    }

    /** Media volume from before the fade began, or -1 when there is nothing to restore. */
    var preFadeVolume: Int
        get() = prefs.getInt(KEY_PRE_FADE_VOLUME, -1)
        set(value) = prefs.edit(commit = true) { putInt(KEY_PRE_FADE_VOLUME, value) }

    var askedForNotifications: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) = prefs.edit { putBoolean(KEY_ASKED_NOTIFICATIONS, value) }

    /** Set when the user flips the lock switch on before granting the permission it needs. */
    var lockEnablePending: Boolean
        get() = prefs.getBoolean(KEY_LOCK_PENDING, false)
        set(value) = prefs.edit { putBoolean(KEY_LOCK_PENDING, value) }

    /** How far the first-launch permission walkthrough has got. */
    var setupStep: Int
        get() = prefs.getInt(KEY_SETUP_STEP, 0)
        set(value) = prefs.edit(commit = true) { putInt(KEY_SETUP_STEP, value) }

    private fun readTimer(): TimerState {
        val endAt = prefs.getLong(KEY_END_AT, 0L)
        if (endAt <= 0L) return TimerState.Idle
        return TimerState.Running(
            startedAt = prefs.getLong(KEY_STARTED_AT, endAt),
            endAt = endAt,
            fadeMs = prefs.getLong(KEY_FADE_MS, 0L),
        )
    }

    private fun readSettings() = Settings(
        lastMinutes = prefs.getInt(KEY_LAST_MINUTES, TimerMath.DEFAULT_MINUTES),
        fadeEnabled = prefs.getBoolean(KEY_FADE_ENABLED, true),
        fadeSeconds = prefs.getInt(KEY_FADE_SECONDS, TimerMath.DEFAULT_FADE_SECONDS),
        lockEnabled = prefs.getBoolean(KEY_LOCK_ENABLED, false),
    )

    companion object {
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_END_AT = "end_at"
        private const val KEY_FADE_MS = "fade_ms"
        private const val KEY_LAST_MINUTES = "last_minutes"
        private const val KEY_FADE_ENABLED = "fade_enabled"
        private const val KEY_FADE_SECONDS = "fade_seconds"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_PRE_FADE_VOLUME = "pre_fade_volume"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
        private const val KEY_LOCK_PENDING = "lock_enable_pending"
        private const val KEY_SETUP_STEP = "setup_step"

        @Volatile
        private var instance: TimerStore? = null

        fun get(context: Context): TimerStore =
            instance ?: synchronized(this) {
                instance ?: TimerStore(context.applicationContext).also { instance = it }
            }
    }
}
