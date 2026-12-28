package com.wellnoted.sleeptimer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterDirector
import com.wellnoted.sleeptimer.character.CompanionState
import com.wellnoted.sleeptimer.data.Settings
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.service.SleepTracker
import com.wellnoted.sleeptimer.service.WakeAlarmService
import com.wellnoted.sleeptimer.sleep.WakeSource
import com.wellnoted.sleeptimer.timer.TimerState
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/** Size of the companion on the timer screen. */
private val COMPANION_SIZE = 132.dp

/** How far, in dp per second, it walks when it wanders. */
private const val WALK_DP_PER_SECOND = 70f

/**
 * The character on the timer screen, floating above everything.
 *
 * - Press and hold, then drag, to move it anywhere; the spot is remembered as its home.
 * - Its pose follows the app: idle, settled in while a timer runs, winding down, asleep afterwards.
 * - It behaves instead of looping: while idle it blinks, waves, yawns and wanders around its home;
 *   while settled in it eats, sways and kicks its feet, then eats again.
 * - Tapping it while idle makes it react (wave or exclaim); tapping while asleep wakes it and ends the
 *   sleep session; tapping at other times gives a little hop.
 */
@Composable
fun BoxScope.FloatingCompanion(store: TimerStore, settings: Settings, timer: TimerState.Running?, now: Long) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val sessions by SleepStore.get(context).sessions.collectAsStateWithLifecycle()
    val ringing by WakeAlarmService.ringing.collectAsStateWithLifecycle()
    val celebrateUntil by SleepTracker.celebrateUntil.collectAsStateWithLifecycle()

    val sleeping = sessions.any { it.isOpen }
    // Times itself: [now] only ticks while a timer runs, which is never the case just after waking. It compares
    // wall-clock time repeatedly because one long delay would not count time the phone spent in deep sleep.
    var celebrating by remember(celebrateUntil) { mutableStateOf(celebrateUntil > System.currentTimeMillis()) }
    LaunchedEffect(celebrateUntil) {
        while (System.currentTimeMillis() < celebrateUntil) delay(500)
        celebrating = false
    }
    val (pack, baseAnim) = CompanionState.resolve(settings, timer, sleeping, ringing, celebrating, now) ?: return

    var reaction by remember { mutableStateOf<CharacterAnim?>(null) }
    var reactionKey by remember { mutableIntStateOf(0) }
    var bump by remember { mutableIntStateOf(0) }
    var walking by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }

    // A reaction belongs to the situation it happened in.
    LaunchedEffect(baseAnim) { reaction = null }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val sizePx = with(density) { COMPANION_SIZE.toPx() }

        // One state object for the whole life of this composable. (Re-creating it whenever the saved position
        // changed left the gesture handlers moving an old copy, so it stopped following the finger.)
        var centre by remember { mutableStateOf(Offset(settings.characterX * widthPx, settings.characterY * heightPx)) }
        val home by rememberUpdatedState(Offset(settings.characterX * widthPx, settings.characterY * heightPx))
        LaunchedEffect(settings.characterX, settings.characterY, widthPx, heightPx) {
            if (!dragging && !walking) centre = home
        }

        fun clamp(o: Offset) = Offset(
            o.x.coerceIn(sizePx / 2, (widthPx - sizePx / 2).coerceAtLeast(sizePx / 2)),
            o.y.coerceIn(sizePx / 2, (heightPx - sizePx / 2).coerceAtLeast(sizePx / 2)),
        )

        // Wander near home while idle.
        val idle = baseAnim == CharacterAnim.IDLE && reaction == null && !dragging
        LaunchedEffect(idle, widthPx, heightPx) {
            walking = false
            if (!idle) return@LaunchedEffect
            val random = Random(System.nanoTime())
            while (true) {
                delay(random.nextLong(7_000, 18_000))
                val target = clamp(
                    Offset(
                        home.x + (random.nextFloat() - 0.5f) * 0.6f * widthPx,
                        home.y + (random.nextFloat() - 0.5f) * 0.3f * heightPx,
                    ),
                )
                val start = centre
                val distanceDp = with(density) { hypot(target.x - start.x, target.y - start.y).toDp().value }
                if (distanceDp < 24f) continue
                walking = true
                val walk = Animatable(start, Offset.VectorConverter)
                walk.animateTo(target, tween((distanceDp / WALK_DP_PER_SECOND * 1000).toInt().coerceIn(900, 7_000), easing = LinearEasing)) {
                    centre = value
                }
                walking = false
            }
        }

        fun saveHome() {
            dragging = false
            store.updateSettings { it.copy(characterX = centre.x / widthPx, characterY = centre.y / heightPx) }
        }

        val onTap by rememberUpdatedState {
            when {
                sleeping -> {
                    // One tap only hints; waking takes a double tap.
                    bump++
                    android.widget.Toast.makeText(context, com.wellnoted.sleeptimer.R.string.double_tap_to_wake, android.widget.Toast.LENGTH_SHORT).show()
                }
                baseAnim == CharacterAnim.IDLE -> {
                    // Wave, exclaim or yawn if this character has such an animation; otherwise a hop.
                    val options = listOf(CharacterAnim.TAP, CharacterAnim.WAVE).filter { it in pack.animations }
                    if (options.isEmpty()) {
                        bump++
                    } else {
                        reaction = options.random()
                        reactionKey++
                    }
                }
                else -> bump++
            }
        }

        Box(
            Modifier
                .offset { IntOffset((centre.x - sizePx / 2).roundToInt(), (centre.y - sizePx / 2).roundToInt()) }
                .size(COMPANION_SIZE)
                .graphicsLayer {
                    val s = if (dragging) 1.12f else 1f
                    scaleX = s
                    scaleY = s
                }
                // onDoubleTap delays single taps, so only attach it while asleep; awake taps stay snappy.
                .pointerInput(sleeping) {
                    if (sleeping) {
                        detectTapGestures(
                            onTap = { onTap() },
                            onDoubleTap = { SleepTracker.endSession(context, WakeSource.MANUAL, skipUpcomingAlarm = true) },
                        )
                    } else {
                        detectTapGestures(onTap = { onTap() })
                    }
                }
                .pointerInput(widthPx, heightPx) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            dragging = true
                            walking = false
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            centre = clamp(centre + amount)
                        },
                        onDragEnd = { saveHome() },
                        onDragCancel = { saveHome() },
                    )
                },
        ) {
            val showing = reaction
            when {
                showing != null -> CharacterView(
                    packId = pack.id,
                    anim = showing,
                    loop = false,
                    playKey = reactionKey,
                    onFinished = { reaction = null },
                    modifier = Modifier.fillMaxSize(),
                )
                CharacterDirector.usesDirector(baseAnim) ->
                    AliveCharacterView(pack.id, baseAnim, Modifier.fillMaxSize(), walking = walking && baseAnim == CharacterAnim.IDLE, bump = bump)
                else -> CharacterView(pack.id, baseAnim, Modifier.fillMaxSize())
            }
        }
    }
}
