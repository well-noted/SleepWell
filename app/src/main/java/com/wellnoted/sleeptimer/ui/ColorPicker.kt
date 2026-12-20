package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellnoted.sleeptimer.theme.ColorMath
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Colour wheel dialog: hue round the wheel, saturation from the centre out, and a brightness
 * slider below. [onPick] receives the final ARGB colour when the user confirms.
 */
@Composable
fun ColorPickerDialog(
    title: String,
    initial: Int,
    confirmText: String,
    dismissText: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val start = remember(initial) { ColorMath.toHsv(initial) }
    var hue by remember { mutableStateOf(start.h) }
    var sat by remember { mutableStateOf(start.s) }
    var value by remember { mutableStateOf(start.v) }
    val color = ColorMath.fromHsv(hue, sat, value)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ColorWheel(
                    hue = hue,
                    saturation = sat,
                    value = value,
                    onChange = { h, s -> hue = h; sat = s },
                    modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f),
                )
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(color))
                            .border(1.dp, Color.Gray, RoundedCornerShape(8.dp)),
                    )
                    Text(ColorMath.toHex(color), fontSize = 16.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color) }) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissText) } },
    )
}

@Composable
private fun ColorWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (hue: Float, saturation: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.pointerInput(Unit) {
            fun pick(p: Offset) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = min(size.width, size.height) / 2f
                val d = p - c
                val degrees = Math.toDegrees(atan2(d.y.toDouble(), d.x.toDouble())).toFloat()
                onChange((degrees + 360f) % 360f, (hypot(d.x, d.y) / r).coerceIn(0f, 1f))
            }
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: continue
                    if (change.pressed) {
                        change.consume()
                        pick(change.position)
                    }
                }
            }
        },
    ) {
        val radius = size.minDimension / 2f
        val hues = (0..360 step 30).map { Color(ColorMath.fromHsv(it.toFloat(), 1f, 1f)) }
        // Sweep angle 0 is 3 o'clock, matching atan2 above, so hue == angle in degrees.
        drawCircle(Brush.sweepGradient(hues, center), radius = radius)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center = center, radius = radius), radius = radius)
        drawCircle(Color.Black.copy(alpha = 1f - value), radius = radius)

        val a = Math.toRadians(hue.toDouble())
        val marker = Offset(center.x + (radius * saturation * cos(a)).toFloat(), center.y + (radius * saturation * sin(a)).toFloat())
        drawCircle(Color.White, radius = 11.dp.toPx(), center = marker, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        drawCircle(Color(ColorMath.fromHsv(hue, saturation, value)), radius = 8.dp.toPx(), center = marker)
    }
}
