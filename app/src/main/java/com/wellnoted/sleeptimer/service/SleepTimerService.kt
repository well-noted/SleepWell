package com.wellnoted.sleeptimer.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.lock.LockAccessibilityService
import com.wellnoted.sleeptimer.timer.TimerMath
import com.wellnoted.sleeptimer.timer.TimerState

/**
 * Runs the countdown. Everything is recomputed from the stored end time on each wake-up, so
 * the in-process handler, the backup alarms and a sticky restart all agree on what to do next.
 */
class SleepTimerService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: TimerStore
    private lateinit var audio: AudioManager
    private lateinit var stopper: PlaybackStopper
    private var wakeLock: PowerManager.WakeLock? = null
    private var timer: TimerState.Running? = null
    private var finishing = false

    override fun onCreate() {
        super.onCreate()
        store = TimerStore.get(this)
        audio = getSystemService(AudioManager::class.java)
        stopper = PlaybackStopper(audio, handler)
        isAlive = true
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent.getIntExtra(EXTRA_MINUTES, store.settings.value.lastMinutes))
            ACTION_EXTEND -> extend()
            ACTION_STOP -> cancel()
            // ACTION_RESUME from an alarm or the app, or a null intent from a sticky restart.
            else -> resume()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isAlive = false
        handler.removeCallbacksAndMessages(null)
        stopper.release()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun start(minutes: Int) {
        if (finishing) abortFinish()
        restorePreFadeVolume()
        val t = TimerMath.start(System.currentTimeMillis(), minutes, store.settings.value.fadeMs)
        timer = t
        store.setTimer(t)
        goForeground(t)
        schedule()
    }

    private fun extend() {
        val t = timer ?: store.timer.value as? TimerState.Running
        if (t == null) {
            shutDown()
            return
        }
        if (finishing) return
        // If the fade had begun, undo it; the fade start moves along with the end.
        restorePreFadeVolume()
        val extended = TimerMath.extend(t) as TimerState.Running
        timer = extended
        store.setTimer(extended)
        goForeground(extended)
        schedule()
    }

    private fun cancel() {
        handler.removeCallbacksAndMessages(null)
        restorePreFadeVolume()
        store.setTimer(TimerMath.stop(store.timer.value))
        shutDown()
    }

    private fun resume() {
        val t = timer ?: store.timer.value as? TimerState.Running
        // Started with startForegroundService, so we must go foreground even if we're about to stop.
        goForeground(t)
        if (t == null) {
            shutDown()
            return
        }
        if (finishing) return
        timer = t
        schedule()
    }

    private fun schedule() {
        val t = timer ?: return
        handler.removeCallbacksAndMessages(null)
        holdWakeLock(t)
        Alarms.schedule(this, t)
        tick()
    }

    private fun tick() {
        val t = timer ?: return
        val now = System.currentTimeMillis()
        when (t.phaseAt(now)) {
            TimerState.Phase.COUNTING -> handler.postDelayed({ tick() }, t.fadeStartAt - now)
            TimerState.Phase.FADING -> fadeStep(t, now)
            TimerState.Phase.ENDED -> finish()
        }
    }

    private fun fadeStep(t: TimerState.Running, now: Long) {
        var from = store.preFadeVolume
        if (from < 0) {
            from = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            store.preFadeVolume = from
        }
        val target = TimerMath.volumeAt(from, t.fadeStartAt, t.endAt, now)
        // Only ever lower it, in case the volume was turned down by hand during the fade.
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) > target) setMusicVolume(target)
        val next = TimerMath.nextFadeStepAt(from, t.fadeStartAt, t.endAt, now)
        handler.postDelayed({ tick() }, (next - now).coerceAtLeast(1))
    }

    private fun finish() {
        finishing = true
        val finished = timer
        handler.removeCallbacksAndMessages(null)
        Alarms.cancel(this)
        val restoreTo = store.preFadeVolume
        if (restoreTo >= 0) setMusicVolume(0)
        stopper.stop { stopped ->
            if (restoreTo >= 0 && stopped) {
                setMusicVolume(restoreTo)
                store.preFadeVolume = -1
            }
            // If it never stopped, the volume stays at 0 and is restored the next time the app opens.
            if (!stopped) Log.w(TAG, "Playback still active after pause attempts")
            lockIfWanted()
            store.setTimer(TimerState.Idle)
            SleepTracker.onTimerEnded(this, finished)
            shutDown()
        }
    }

    private fun abortFinish() {
        handler.removeCallbacksAndMessages(null)
        stopper.release()
        finishing = false
    }

    private fun lockIfWanted() {
        if (!store.settings.value.lockEnabled) return
        if (!LockAccessibilityService.lockScreen()) {
            Log.w(TAG, "Lock requested but the accessibility service isn't available")
            Notifications.showLockFailed(this)
        }
    }

    private fun shutDown() {
        handler.removeCallbacksAndMessages(null)
        Alarms.cancel(this)
        stopper.release()
        releaseWakeLock()
        timer = null
        finishing = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun restorePreFadeVolume() {
        val v = store.preFadeVolume
        if (v >= 0) {
            setMusicVolume(v)
            store.preFadeVolume = -1
        }
    }

    private fun setMusicVolume(volume: Int) {
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0) }
            .onFailure { Log.w(TAG, "Couldn't set media volume", it) }
    }

    private fun goForeground(t: TimerState.Running?) {
        val notification = Notifications.timer(this, t)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(Notifications.TIMER_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(Notifications.TIMER_ID, notification)
            }
        } catch (e: RuntimeException) {
            // e.g. ForegroundServiceStartNotAllowedException; the timer keeps running while the process lives.
            Log.w(TAG, "Couldn't enter the foreground", e)
        }
    }

    private fun holdWakeLock(t: TimerState.Running) {
        val wl = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SleepWell:timer")
            .apply { setReferenceCounted(false) }
            .also { wakeLock = it }
        // Covers the countdown plus the stop sequence; released as soon as the timer finishes or stops.
        wl.acquire(t.remainingMs(System.currentTimeMillis()) + WAKE_LOCK_MARGIN_MS)
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
    }

    companion object {
        private const val TAG = "SleepTimerService"
        private const val WAKE_LOCK_MARGIN_MS = 2 * 60_000L

        const val ACTION_START = "com.wellnoted.sleeptimer.action.START"
        const val ACTION_EXTEND = "com.wellnoted.sleeptimer.action.EXTEND"
        const val ACTION_STOP = "com.wellnoted.sleeptimer.action.STOP"
        const val ACTION_RESUME = "com.wellnoted.sleeptimer.action.RESUME"
        private const val EXTRA_MINUTES = "minutes"

        /** True while the service exists in this process. */
        @Volatile
        var isAlive = false
            private set

        fun intent(context: Context, action: String): Intent =
            Intent(context, SleepTimerService::class.java).setAction(action)

        fun start(context: Context, minutes: Int) {
            ContextCompat.startForegroundService(context, intent(context, ACTION_START).putExtra(EXTRA_MINUTES, minutes))
        }

        fun resume(context: Context) {
            ContextCompat.startForegroundService(context, intent(context, ACTION_RESUME))
        }

        fun extend(context: Context) {
            context.startService(intent(context, ACTION_EXTEND))
        }

        fun stop(context: Context) {
            context.startService(intent(context, ACTION_STOP))
        }
    }
}
