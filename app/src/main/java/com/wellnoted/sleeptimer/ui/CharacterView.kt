package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterLogic
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/** One image in the playback sequence: an authored frame or a generated in-between. */
private class Step(val bitmap: ImageBitmap, val baseFrame: Int, val ms: Float)

/**
 * Plays [anim] from the pack's drawables.
 *
 * - Looping animations repeat from [CharacterAnim.loopFrom]; others hold their last frame and call [onFinished].
 * - [inBetweens] also plays any generated in-between frames (`..._t1`) found for the pack.
 * - [crossfade] blends smoothly from each image to the next instead of cutting.
 * - [breathing] adds a slow squash-and-stretch from the bottom edge to calm animations.
 * - [forcedFrame] (1-based) freezes on one authored frame, for the debug preview.
 * - [speed] scales the frame rate (2 = twice as fast).
 */
@Composable
fun CharacterView(
    packId: String,
    anim: CharacterAnim,
    modifier: Modifier = Modifier,
    speed: Float = 1f,
    loop: Boolean = anim.loops,
    forcedFrame: Int? = null,
    playKey: Any = 0,
    inBetweens: Boolean = true,
    crossfade: Boolean = true,
    breathing: Boolean = true,
    onFinished: () -> Unit = {},
    onFrame: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val steps: List<Step> = remember(packId, anim, inBetweens) {
        val baseMs = CharacterLogic.frameDurationMs(anim).toFloat()
        buildList {
            for (n in 1..anim.frames) {
                val tweens = if (inBetweens) {
                    generateSequence(1) { it + 1 }
                        .map { k -> resId(context, CharacterLogic.tweenFrameName(packId, anim, n, k)) }
                        .takeWhile { it != 0 }
                        .toList()
                } else {
                    emptyList()
                }
                val ms = baseMs / (tweens.size + 1)
                val base = resId(context, CharacterLogic.frameName(packId, anim, n))
                if (base != 0) add(Step(ImageBitmap.imageResource(context.resources, base), n, ms))
                tweens.forEach { add(Step(ImageBitmap.imageResource(context.resources, it), n, ms)) }
            }
        }
    }
    if (steps.isEmpty()) return

    val loopStart = steps.indexOfFirst { it.baseFrame >= anim.loopFrom }.coerceAtLeast(0)
    val finished by rememberUpdatedState(onFinished)
    val reportFrame by rememberUpdatedState(onFrame)
    val effectiveBreathing = breathing && forcedFrame == null
    val breathMs = if (effectiveBreathing) CharacterLogic.breathPeriodMs(anim) else null

    var position by remember(packId, anim, playKey, inBetweens) { mutableFloatStateOf(0f) }
    var clockMs by remember(packId, anim, playKey) { mutableFloatStateOf(0f) }

    LaunchedEffect(packId, anim, playKey, speed, loop, forcedFrame, inBetweens, breathMs) {
        var lastReported = -1
        var last = androidx.compose.runtime.withFrameNanos { it }
        var pos = 0f
        var done = false
        while (true) {
            val nowNanos = androidx.compose.runtime.withFrameNanos { it }
            val dtMs = (nowNanos - last) / 1_000_000f
            last = nowNanos
            clockMs += dtMs

            if (forcedFrame != null) {
                pos = steps.indexOfFirst { it.baseFrame == forcedFrame }.coerceAtLeast(0).toFloat()
            } else if (!done) {
                val idx = floor(pos).toInt().coerceIn(0, steps.size - 1)
                pos += dtMs * speed.coerceAtLeast(0.05f) / steps[idx].ms
                if (pos >= steps.size) {
                    if (loop) {
                        pos = CharacterLogic.wrapLoop(pos, steps.size, loopStart)
                    } else {
                        pos = steps.size - 1f
                        done = true
                        finished()
                    }
                }
            }
            position = pos
            val base = steps[floor(pos).toInt().coerceIn(0, steps.size - 1)].baseFrame
            if (base != lastReported) {
                lastReported = base
                reportFrame(base)
            }
            // Nothing is animating once a one-shot animation has finished, unless it is breathing.
            if (done && breathMs == null) break
        }
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            val period = breathMs
            if (period != null) {
                val s = sin(clockMs / period * 2f * PI.toFloat())
                scaleY = 1f + 0.014f * s
                scaleX = 1f - 0.007f * s
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
        },
    ) {
        val i = floor(position).toInt().coerceIn(0, steps.size - 1)
        val frac = position - floor(position)
        val edge = min(size.width, size.height)
        val dst = IntSize(edge.toInt(), edge.toInt())
        val at = IntOffset(((size.width - edge) / 2f).toInt(), ((size.height - edge) / 2f).toInt())

        val nextIndex = when {
            i + 1 < steps.size -> i + 1
            loop -> loopStart
            else -> i
        }
        val blending = crossfade && forcedFrame == null && nextIndex != i && frac > 0f
        // Both images are fully visible at the midpoint (no dip in opacity), then the old one fades out.
        val curAlpha = if (blending) min(1f, 2f * (1f - frac)) else 1f
        drawImage(steps[i].bitmap, dstOffset = at, dstSize = dst, alpha = curAlpha, filterQuality = FilterQuality.High)
        if (blending) {
            drawImage(steps[nextIndex].bitmap, dstOffset = at, dstSize = dst, alpha = min(1f, 2f * frac), filterQuality = FilterQuality.High)
        }
    }
}

private fun resId(context: android.content.Context, name: String): Int =
    context.resources.getIdentifier(name, "drawable", context.packageName)
