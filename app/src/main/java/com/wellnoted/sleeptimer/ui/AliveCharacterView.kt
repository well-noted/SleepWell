package com.wellnoted.sleeptimer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterLogic
import com.wellnoted.sleeptimer.character.CharacterPacks
import com.wellnoted.sleeptimer.character.ClipPlayer
import com.wellnoted.sleeptimer.character.Motion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * A character that behaves, not loops: a [ClipPlayer] strings together short clips (eat, sway, wave, blink...)
 * and this view cross-fades between frames and adds sway, waddle and breathing movement on top.
 * [walking] makes it hold a standing pose and waddle (the caller moves it across the screen); changing
 * [bump] makes it hop once (a reaction to being tapped when there is no tap animation to play).
 */
@Composable
fun AliveCharacterView(
    packId: String,
    anim: CharacterAnim,
    modifier: Modifier = Modifier,
    walking: Boolean = false,
    bump: Int = 0,
) {
    val context = LocalContext.current
    val pack = CharacterPacks.byId(packId) ?: return
    val player = remember(packId, anim) { ClipPlayer(anim, pack, Random(System.nanoTime())) }
    val cache = remember(packId) { HashMap<String, ImageBitmap?>() }

    fun bitmap(a: CharacterAnim, frame: Int): ImageBitmap? = cache.getOrPut("${a.key}/$frame") {
        val id = context.resources.getIdentifier(CharacterLogic.frameName(packId, a, frame), "drawable", context.packageName)
        if (id == 0) null else ImageBitmap.imageResource(context.resources, id)
    }

    var current by remember(player) { mutableStateOf(player.frame()) }
    var previous by remember(player) { mutableStateOf<Pair<CharacterAnim, Int>?>(null) }
    var blend by remember(player) { mutableFloatStateOf(1f) }
    var blendMs by remember(player) { mutableFloatStateOf(120f) }
    var clock by remember { mutableFloatStateOf(0f) }
    var motion by remember(player) { mutableStateOf(player.motion) }
    var amount by remember(player) { mutableFloatStateOf(1f) } // eases a new movement in so it never pops
    var hop by remember { mutableFloatStateOf(0f) }
    val walkingNow by rememberUpdatedState(walking)

    LaunchedEffect(player) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000L).coerceIn(0L, 100L)
            last = now
            clock += dt
            player.walking = walkingNow
            player.advance(dt)

            val frame = player.frame()
            if (frame != current) {
                previous = current
                current = frame
                blend = 0f
                blendMs = (player.clip.frameMs / 2f).coerceIn(60f, 150f)
            }
            if (blend < 1f) blend = min(1f, blend + dt / blendMs)

            if (player.motion != motion) {
                motion = player.motion
                amount = 0f
            }
            if (amount < 1f) amount = min(1f, amount + dt / 350f)
        }
    }

    LaunchedEffect(bump) {
        if (bump > 0) animate(0f, 1f, animationSpec = tween(450, easing = LinearEasing)) { v, _ -> hop = v }
        hop = 0f
    }

    Canvas(
        modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val t = clock / 1000f
            val a = amount
            when (motion) {
                Motion.BREATHE -> {
                    val s = sin(t / 3.8f * 2f * PI.toFloat())
                    scaleY = 1f + 0.014f * s * a
                    scaleX = 1f - 0.007f * s * a
                }
                Motion.SWAY -> {
                    // Side to side, like kicking feet off the edge of a seat.
                    val s = sin(t / 2.4f * 2f * PI.toFloat())
                    rotationZ = 4.5f * s * a
                    translationX = 4.dp.toPx() * s * a
                }
                Motion.WADDLE -> {
                    val s = sin(t / 0.5f * 2f * PI.toFloat())
                    rotationZ = 6f * s * a
                    translationY = -5.dp.toPx() * abs(s) * a
                }
                Motion.NONE -> Unit
            }
            if (hop > 0f) translationY -= 18.dp.toPx() * sin(hop * PI.toFloat())
        },
    ) {
        val edge = minOf(size.width, size.height).toInt()
        val dst = IntSize(edge, edge)
        val at = IntOffset(((size.width - edge) / 2f).toInt(), ((size.height - edge) / 2f).toInt())
        // Both images are fully visible at the midpoint (no dip in opacity), then the old one fades out.
        val prev = previous
        if (prev != null && blend < 1f) {
            bitmap(prev.first, prev.second)?.let {
                drawImage(it, dstOffset = at, dstSize = dst, alpha = min(1f, 2f * (1f - blend)), filterQuality = FilterQuality.High)
            }
        }
        bitmap(current.first, current.second)?.let {
            drawImage(it, dstOffset = at, dstSize = dst, alpha = if (prev != null && blend < 1f) min(1f, 2f * blend) else 1f, filterQuality = FilterQuality.High)
        }
    }
}
