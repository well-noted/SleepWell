package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.wellnoted.sleeptimer.timer.TimerMath
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ring with a filled arc from 12 o'clock and a knob at its end. One full turn is
 * [TimerMath.DIAL_MINUTES]. Dragging is only active when [onMinutesChange] is non-null.
 */
@Composable
fun Dial(
    sweepFraction: Float,
    minutes: Int,
    onMinutesChange: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    val haptics = LocalHapticFeedback.current
    val currentMinutes by rememberUpdatedState(minutes)
    val onChange by rememberUpdatedState(onMinutesChange)
    val draggable = onMinutesChange != null

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(draggable) {
                if (!draggable) return@pointerInput
                var value = currentMinutes
                fun update(position: Offset, previous: Int?) {
                    val d = position - Offset(size.width / 2f, size.height / 2f)
                    val degrees = Math.toDegrees(atan2(d.x, -d.y).toDouble()).toFloat()
                    val next = TimerMath.minutesForAngle(degrees, previous)
                    if (next != value) {
                        value = next
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChange?.invoke(next)
                    }
                }
                detectDragGestures(
                    onDragStart = { value = currentMinutes; update(it, null) },
                    onDrag = { change, _ ->
                        change.consume()
                        update(change.position, value)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val knobRadius = 17.dp.toPx()
            val radius = size.minDimension / 2f - knobRadius - 2.dp.toPx()
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2, radius * 2)

            drawCircle(Color(palette.dialTrack), radius = radius, style = Stroke(stroke))

            val sweep = sweepFraction.coerceIn(0f, 1f)
            if (sweep > 0f) {
                // Canvas angles start at 3 o'clock; rotate so both the arc and its gradient start at 12.
                rotate(-90f) {
                    drawArc(
                        brush = Brush.sweepGradient(0f to Color(palette.dialStart), sweep to Color(palette.dialEnd), center = center),
                        startAngle = 0f,
                        sweepAngle = sweep * 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                }
            }

            val angle = Math.toRadians(sweep * 360.0 - 90.0)
            val knob = Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat())
            drawCircle(Color(palette.knob), radius = knobRadius, center = knob)
        }
        content()
    }
}
