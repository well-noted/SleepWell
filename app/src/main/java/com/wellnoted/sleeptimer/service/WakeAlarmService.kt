package com.wellnoted.sleeptimer.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.data.AlarmStore
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.sleep.WakeAlarmMath
import com.wellnoted.sleeptimer.sleep.WakeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Rings the wake-up alarm with the chosen tone until it is dismissed, snoozed or times out. */
class WakeAlarmService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var currentAlarmId = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                dismiss()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                WakeAlarm.snooze(this, currentAlarmId)
                SleepStore.get(this).recordSnooze()
                stopRinging()
                return START_NOT_STICKY
            }
        }
        currentAlarmId = intent?.getLongExtra(WakeAlarm.EXTRA_ALARM_ID, -1L) ?: -1L
        startRinging()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releasePlayer()
        restoreAlarmVolume()
        wakeLock?.takeIf { it.isHeld }?.release()
        _ringing.value = false
        super.onDestroy()
    }

    private fun startRinging() {
        goForeground()
        _ringing.value = true
        releasePlayer()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SleepWell:wake")
            .also { it.acquire(WakeAlarmMath.AUTO_SILENCE_MS + 30_000L) }
        val settings = TimerStore.get(this).settings.value
        if (settings.wakeMode.plays) {
            raiseAlarmVolume(settings.wakeVolumePercent)
            playTone()
        }
        if (settings.wakeMode.vibrates) vibrate()
        handler.removeCallbacksAndMessages(null)
        // Stop eventually if nobody is there; the session stays open and the user can still end it.
        handler.postDelayed({ stopRinging() }, WakeAlarmMath.AUTO_SILENCE_MS)
    }

    private fun dismiss() {
        // Endpoint of the night: closes the sleep session (if tracking) and wakes the character.
        SleepTracker.endSession(this, WakeSource.ALARM)
        WakeAlarm.sync(this)
        stopRinging()
    }

    /**
     * The alarm uses the phone's alarm volume, which is independent of the ringer's silent/vibrate
     * switch but can itself be turned to zero. Set it to the chosen level for the ring, and put it
     * back afterwards (the previous level is saved so a killed process can still restore it).
     */
    private fun raiseAlarmVolume(percent: Int) {
        val audio = getSystemService(AudioManager::class.java)
        val store = TimerStore.get(this)
        runCatching {
            if (store.preAlarmVolume < 0) store.preAlarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, WakeAlarmMath.volumeStep(percent, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)), 0)
        }.onFailure { Log.w(TAG, "Couldn't set the alarm volume", it) }
    }

    private fun restoreAlarmVolume() {
        val store = TimerStore.get(this)
        val previous = store.preAlarmVolume
        if (previous < 0) return
        runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, previous, 0) }
        store.preAlarmVolume = -1
    }

    private fun stopRinging() {
        handler.removeCallbacksAndMessages(null)
        releasePlayer()
        restoreAlarmVolume()
        runCatching { vibrator()?.cancel() }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun playTone() {
        val chosen = AlarmStore.get(this).get(currentAlarmId)?.toneUri?.let(Uri::parse)
        val candidates = listOfNotNull(
            chosen,
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in candidates) {
            val p = MediaPlayer()
            try {
                p.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                p.setDataSource(this, uri)
                p.isLooping = true
                p.prepare()
                p.start()
                player = p
                return
            } catch (e: Exception) {
                // A custom tone can disappear (file deleted, permission revoked); try the next one.
                Log.w(TAG, "Couldn't play $uri", e)
                runCatching { p.release() }
            }
        }
    }

    private fun releasePlayer() {
        player?.let { p ->
            runCatching { if (p.isPlaying) p.stop() }
            runCatching { p.release() }
        }
        player = null
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }

    private fun vibrate() {
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 800), 0)
            val v = vibrator() ?: return
            // Tag it as an alarm so it isn't suppressed by the phone's silent or vibrate settings.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build())
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        }
    }

    private fun goForeground() {
        val notification = Notifications.wakeAlarm(this)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(Notifications.WAKE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(Notifications.WAKE_ID, notification)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Couldn't enter the foreground", e)
        }
    }

    companion object {
        private const val TAG = "WakeAlarmService"
        const val ACTION_RING = "com.wellnoted.sleeptimer.action.RING"
        const val ACTION_DISMISS = "com.wellnoted.sleeptimer.action.DISMISS"
        const val ACTION_SNOOZE = "com.wellnoted.sleeptimer.action.SNOOZE"

        private val _ringing = MutableStateFlow(false)

        /** True while the alarm is sounding; the character uses this to jump out of bed. */
        val ringing: StateFlow<Boolean> = _ringing.asStateFlow()

        fun intent(context: Context, action: String): Intent =
            Intent(context, WakeAlarmService::class.java).setAction(action)

        fun ring(context: Context, alarmId: Long = -1L) {
            ContextCompat.startForegroundService(context, intent(context, ACTION_RING).putExtra(WakeAlarm.EXTRA_ALARM_ID, alarmId))
        }

        fun dismiss(context: Context) {
            context.startService(intent(context, ACTION_DISMISS))
        }

        fun snooze(context: Context) {
            context.startService(intent(context, ACTION_SNOOZE))
        }
    }
}
