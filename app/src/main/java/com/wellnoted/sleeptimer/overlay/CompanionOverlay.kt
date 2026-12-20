package com.wellnoted.sleeptimer.overlay

import android.app.Application
import android.content.Intent
import android.graphics.PixelFormat
import android.provider.Settings as AndroidSettings
import android.util.Log
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import com.wellnoted.sleeptimer.character.CompanionState
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.service.SleepTracker
import com.wellnoted.sleeptimer.service.WakeAlarmService
import com.wellnoted.sleeptimer.sleep.WakeSource
import com.wellnoted.sleeptimer.timer.TimerState
import com.wellnoted.sleeptimer.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Shows the companion on top of other apps while a sleep timer runs or a sleep session is open, but only
 * when SleepWell itself is not on screen (then the in-app companion is shown instead) and only if the user
 * turned it on and granted "Display over other apps". Press and hold to drag it; tap to open the app, or
 * to wake it when it is asleep. It lives as long as the process, which the timer and tracking services
 * keep alive.
 */
object CompanionOverlay {
    private const val TAG = "CompanionOverlay"
    private const val SIZE_DP = 112

    private var started = false
    private var view: OverlayView? = null
    private var params: WindowManager.LayoutParams? = null

    fun canDraw(app: Application): Boolean = AndroidSettings.canDrawOverlays(app)

    fun start(app: Application) {
        if (started) return
        started = true
        val store = TimerStore.get(app)
        val sleepStore = SleepStore.get(app)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        // Re-evaluate whenever anything that matters changes, and every few seconds (the wind-down pose
        // depends on the clock, and the permission can be granted at any time).
        val ticker = flow { while (true) { emit(Unit); delay(5_000) } }
        scope.launch {
            merge(
                store.settings.map { },
                store.timer.map { },
                sleepStore.sessions.map { },
                WakeAlarmService.ringing.map { },
                AppVisibility.visible.map { },
                ticker,
            ).collect {
                try {
                    evaluate(app, store, sleepStore)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "Overlay update failed", e)
                    remove(app)
                }
            }
        }
    }

    private fun evaluate(app: Application, store: TimerStore, sleepStore: SleepStore) {
        val settings = store.settings.value
        val timer = store.timer.value as? TimerState.Running
        val sleeping = sleepStore.active != null
        val wanted = settings.characterEnabled && settings.overlayEnabled && canDraw(app) &&
            (timer != null || sleeping) && !AppVisibility.visible.value && !WakeAlarmService.ringing.value
        if (!wanted) {
            remove(app)
            return
        }
        val (pack, anim) = CompanionState.resolve(settings, timer, sleeping, false, false, System.currentTimeMillis())
            ?: run { remove(app); return }
        val v = view ?: add(app, store, sleeping)
        v.show(pack.id, anim)
    }

    private fun add(app: Application, store: TimerStore, sleepingNow: Boolean): OverlayView {
        val wm = app.getSystemService(WindowManager::class.java)
        val metrics = app.resources.displayMetrics
        val size = (SIZE_DP * metrics.density).roundToInt()
        val s = store.settings.value
        val lp = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (s.overlayX * (metrics.widthPixels - size)).roundToInt()
            y = (s.overlayY * (metrics.heightPixels - size)).roundToInt()
        }
        val v = OverlayView(app)
        attachTouch(app, v, lp, wm, store)
        wm.addView(v, lp)
        view = v
        params = lp
        return v
    }

    private fun remove(app: Application) {
        val v = view ?: return
        v.stop()
        runCatching { app.getSystemService(WindowManager::class.java).removeView(v) }
        view = null
        params = null
    }

    /** Long-press then drag moves it (and remembers where); a short tap wakes it or opens the app. */
    private fun attachTouch(app: Application, v: OverlayView, lp: WindowManager.LayoutParams, wm: WindowManager, store: TimerStore) {
        val slop = ViewConfiguration.get(app).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var moved = false
        var dragMoved = false
        val longPress = Runnable {
            dragging = true
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y
                    dragging = false; moved = false; dragMoved = false
                    v.postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop)) {
                        moved = true
                        v.removeCallbacks(longPress)
                    }
                    if (dragging) {
                        if (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop) dragMoved = true
                        val m = app.resources.displayMetrics
                        lp.x = (startX + dx).roundToInt().coerceIn(0, (m.widthPixels - lp.width).coerceAtLeast(0))
                        lp.y = (startY + dy).roundToInt().coerceIn(0, (m.heightPixels - lp.height).coerceAtLeast(0))
                        runCatching { wm.updateViewLayout(v, lp) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(longPress)
                    val m = app.resources.displayMetrics
                    val tapped = e.actionMasked == MotionEvent.ACTION_UP && (if (dragging) !dragMoved else !moved)
                    when {
                        // Held a little long but never moved: that was a tap, not a drag.
                        tapped -> {
                            v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            onTap(app)
                        }
                        dragging -> store.updateSettings {
                            it.copy(
                                overlayX = lp.x / (m.widthPixels - lp.width).coerceAtLeast(1).toFloat(),
                                overlayY = lp.y / (m.heightPixels - lp.height).coerceAtLeast(1).toFloat(),
                            )
                        }
                    }
                    dragging = false
                }
            }
            true
        }
    }

    private var lastTapAt = 0L

    /** Tapping wakes it if it is asleep (finishing the night and skipping an alarm that was about to ring), then opens the app. */
    private fun onTap(app: Application) {
        if (SleepStore.get(app).active != null) {
            // Asleep: a single tap only hints; a second tap within 300 ms wakes it.
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastTapAt > 300L) {
                lastTapAt = now
                android.widget.Toast.makeText(app, com.wellnoted.sleeptimer.R.string.double_tap_to_wake, android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            lastTapAt = 0L
            SleepTracker.endSession(app, WakeSource.MANUAL, skipUpcomingAlarm = true)
        }
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
