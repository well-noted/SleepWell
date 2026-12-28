package com.wellnoted.sleeptimer.data

import android.content.Context
import androidx.core.content.edit
import com.wellnoted.sleeptimer.sleep.WakeAlarmMath
import com.wellnoted.sleeptimer.sleep.WakeMode
import com.wellnoted.sleeptimer.theme.AppPalette
import com.wellnoted.sleeptimer.theme.AppPalettes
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
    /** A preset id from [AppPalettes], or [AppPalettes.CUSTOM_ID] to use [customPalette]. */
    val paletteId: String = AppPalettes.default.id,
    val customPalette: AppPalette = AppPalettes.default.palette,
    /** Optional features, all off until the user turns them on. */
    val characterEnabled: Boolean = false,
    /** Which [com.wellnoted.sleeptimer.character.CharacterPacks] entry to show; unknown ids fall back to the default. */
    val characterId: String = "",
    /** Centre of the on-screen companion, as fractions of the timer screen. */
    val characterX: Float = 0.18f,
    val characterY: Float = 0.86f,
    /** Also show the companion over other apps while a timer runs or a sleep session is open. */
    val overlayEnabled: Boolean = false,
    /** Top-left of the overlay companion, as fractions of the free screen space. */
    val overlayX: Float = 0.78f,
    val overlayY: Float = 0.30f,
    val trackingEnabled: Boolean = false,
    val wakeAlarmEnabled: Boolean = false,
    val wakeHour: Int = 7,
    val wakeMinute: Int = 0,
    /** Ringtone URI string for the wake-up alarm; null means the system default alarm sound. */
    val wakeToneUri: String? = null,
    /** Sound, vibration, or both. The alarm sound ignores the phone's silent/vibrate switch. */
    val wakeMode: WakeMode = WakeMode.SOUND_AND_VIBRATE,
    /** How loud the alarm is, as a percentage of the alarm stream (applied for the duration of the ring). */
    val wakeVolumePercent: Int = WakeAlarmMath.DEFAULT_VOLUME_PERCENT,
    /** Check GitHub for new versions; the only thing that uses the network, so off until turned on. */
    val updatesEnabled: Boolean = false,
) {
    val fadeMs: Long get() = if (fadeEnabled) fadeSeconds * 1000L else 0L

    /** The colours in effect; an unknown preset id falls back to the default. */
    val palette: AppPalette
        get() = if (paletteId == AppPalettes.CUSTOM_ID) customPalette else (AppPalettes.byId(paletteId) ?: AppPalettes.default).palette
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
                wakeHour = it.wakeHour.coerceIn(0, 23),
                characterX = it.characterX.coerceIn(0f, 1f),
                characterY = it.characterY.coerceIn(0f, 1f),
                overlayX = it.overlayX.coerceIn(0f, 1f),
                overlayY = it.overlayY.coerceIn(0f, 1f),
                wakeMinute = it.wakeMinute.coerceIn(0, 59),
                wakeVolumePercent = it.wakeVolumePercent.coerceIn(WakeAlarmMath.MIN_VOLUME_PERCENT, WakeAlarmMath.MAX_VOLUME_PERCENT),
            )
        }
        prefs.edit {
            putInt(KEY_LAST_MINUTES, s.lastMinutes)
            putBoolean(KEY_FADE_ENABLED, s.fadeEnabled)
            putInt(KEY_FADE_SECONDS, s.fadeSeconds)
            putBoolean(KEY_LOCK_ENABLED, s.lockEnabled)
            putString(KEY_PALETTE_ID, s.paletteId)
            putString(KEY_CUSTOM_PALETTE, s.customPalette.encode())
            putBoolean(KEY_CHARACTER_ENABLED, s.characterEnabled)
            putString(KEY_CHARACTER_ID, s.characterId)
            putFloat(KEY_CHARACTER_X, s.characterX)
            putFloat(KEY_CHARACTER_Y, s.characterY)
            putBoolean(KEY_OVERLAY_ENABLED, s.overlayEnabled)
            putFloat(KEY_OVERLAY_X, s.overlayX)
            putFloat(KEY_OVERLAY_Y, s.overlayY)
            putBoolean(KEY_TRACKING_ENABLED, s.trackingEnabled)
            putBoolean(KEY_WAKE_ENABLED, s.wakeAlarmEnabled)
            putInt(KEY_WAKE_HOUR, s.wakeHour)
            putInt(KEY_WAKE_MINUTE, s.wakeMinute)
            if (s.wakeToneUri != null) putString(KEY_WAKE_TONE, s.wakeToneUri) else remove(KEY_WAKE_TONE)
            putString(KEY_WAKE_MODE, s.wakeMode.name)
            putInt(KEY_WAKE_VOLUME, s.wakeVolumePercent)
            putBoolean(KEY_UPDATES_ENABLED, s.updatesEnabled)
        }
        _settings.value = s
    }

    /** When GitHub was last successfully asked for a new version. */
    var lastUpdateCheck: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_UPDATE_CHECK, value) }

    /** A newer release was found and hasn't been installed yet. */
    var updateAvailable: Boolean
        get() = prefs.getBoolean(KEY_UPDATE_AVAILABLE, false)
        set(value) = prefs.edit { putBoolean(KEY_UPDATE_AVAILABLE, value) }

    /** Alarm-stream volume from before the wake-up alarm raised it, or -1 when there is nothing to restore. */
    var preAlarmVolume: Int
        get() = prefs.getInt(KEY_PRE_ALARM_VOLUME, -1)
        set(value) = prefs.edit(commit = true) { putInt(KEY_PRE_ALARM_VOLUME, value) }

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
        paletteId = prefs.getString(KEY_PALETTE_ID, null) ?: AppPalettes.default.id,
        customPalette = AppPalette.decode(prefs.getString(KEY_CUSTOM_PALETTE, null)) ?: AppPalettes.default.palette,
        characterEnabled = prefs.getBoolean(KEY_CHARACTER_ENABLED, false),
        characterId = prefs.getString(KEY_CHARACTER_ID, "").orEmpty(),
        characterX = prefs.getFloat(KEY_CHARACTER_X, 0.18f).coerceIn(0f, 1f),
        characterY = prefs.getFloat(KEY_CHARACTER_Y, 0.86f).coerceIn(0f, 1f),
        overlayEnabled = prefs.getBoolean(KEY_OVERLAY_ENABLED, false),
        overlayX = prefs.getFloat(KEY_OVERLAY_X, 0.78f).coerceIn(0f, 1f),
        overlayY = prefs.getFloat(KEY_OVERLAY_Y, 0.30f).coerceIn(0f, 1f),
        trackingEnabled = prefs.getBoolean(KEY_TRACKING_ENABLED, false),
        wakeAlarmEnabled = prefs.getBoolean(KEY_WAKE_ENABLED, false),
        wakeHour = prefs.getInt(KEY_WAKE_HOUR, 7),
        wakeMinute = prefs.getInt(KEY_WAKE_MINUTE, 0),
        wakeToneUri = prefs.getString(KEY_WAKE_TONE, null),
        wakeMode = WakeMode.entries.firstOrNull { it.name == prefs.getString(KEY_WAKE_MODE, null) } ?: WakeMode.SOUND_AND_VIBRATE,
        wakeVolumePercent = prefs.getInt(KEY_WAKE_VOLUME, WakeAlarmMath.DEFAULT_VOLUME_PERCENT)
            .coerceIn(WakeAlarmMath.MIN_VOLUME_PERCENT, WakeAlarmMath.MAX_VOLUME_PERCENT),
        updatesEnabled = prefs.getBoolean(KEY_UPDATES_ENABLED, false),
    )

    companion object {
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_END_AT = "end_at"
        private const val KEY_FADE_MS = "fade_ms"
        private const val KEY_LAST_MINUTES = "last_minutes"
        private const val KEY_FADE_ENABLED = "fade_enabled"
        private const val KEY_FADE_SECONDS = "fade_seconds"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_PALETTE_ID = "palette_id"
        private const val KEY_CUSTOM_PALETTE = "custom_palette"
        private const val KEY_CHARACTER_ENABLED = "character_enabled"
        private const val KEY_CHARACTER_ID = "character_id"
        private const val KEY_CHARACTER_X = "character_x"
        private const val KEY_CHARACTER_Y = "character_y"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_OVERLAY_X = "overlay_x"
        private const val KEY_OVERLAY_Y = "overlay_y"
        private const val KEY_TRACKING_ENABLED = "tracking_enabled"
        private const val KEY_WAKE_ENABLED = "wake_enabled"
        private const val KEY_WAKE_HOUR = "wake_hour"
        private const val KEY_WAKE_MINUTE = "wake_minute"
        private const val KEY_WAKE_TONE = "wake_tone"
        private const val KEY_WAKE_MODE = "wake_mode"
        private const val KEY_WAKE_VOLUME = "wake_volume"
        private const val KEY_PRE_ALARM_VOLUME = "pre_alarm_volume"
        private const val KEY_PRE_FADE_VOLUME = "pre_fade_volume"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"
        private const val KEY_LOCK_PENDING = "lock_enable_pending"
        private const val KEY_SETUP_STEP = "setup_step"
        private const val KEY_UPDATES_ENABLED = "updates_enabled"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_UPDATE_AVAILABLE = "update_available"

        @Volatile
        private var instance: TimerStore? = null

        fun get(context: Context): TimerStore =
            instance ?: synchronized(this) {
                instance ?: TimerStore(context.applicationContext).also { instance = it }
            }
    }
}
