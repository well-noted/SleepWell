package com.wellnoted.sleeptimer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.wellnoted.sleeptimer.sleep.ChartMath
import com.wellnoted.sleeptimer.sleep.DailySleep
import com.wellnoted.sleeptimer.sleep.NightBar
import com.wellnoted.sleeptimer.sleep.SleepMath
import com.wellnoted.sleeptimer.theme.AppPalette
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LEFT_PAD = 34.dp
private val BOTTOM_PAD = 22.dp
private val TOP_PAD = 20.dp

/** Both charts share this: tap or drag horizontally to pick a day. */
private fun Modifier.dayPicker(count: Int, onSelect: (Int) -> Unit): Modifier =
    this
        .pointerInput(count) {
            detectTapGestures { o -> onSelect(ChartMath.slotIndex(o.x, LEFT_PAD.toPx(), size.width - LEFT_PAD.toPx(), count)) }
        }
        .pointerInput(count) {
            detectHorizontalDragGestures(
                onDragStart = { o -> onSelect(ChartMath.slotIndex(o.x, LEFT_PAD.toPx(), size.width - LEFT_PAD.toPx(), count)) },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    onSelect(ChartMath.slotIndex(change.position.x, LEFT_PAD.toPx(), size.width - LEFT_PAD.toPx(), count))
                },
            )
        }

@Composable
private fun rememberDayLabelFormat(count: Int): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(count, locale) { DateTimeFormatter.ofPattern(if (count <= 7) "EEE" else "d MMM", locale) }
}

private fun DrawScope.drawLabels(
    measurer: TextMeasurer,
    dates: List<LocalDate>,
    format: DateTimeFormatter,
    style: TextStyle,
    plotLeft: Float,
    plotBottom: Float,
) {
    val slot = (size.width - plotLeft) / dates.size
    val every = ChartMath.labelEvery(dates.size)
    dates.forEachIndexed { i, d ->
        if ((dates.size - 1 - i) % every != 0) return@forEachIndexed
        val label = measurer.measure(d.format(format), style)
        val x = (plotLeft + slot * (i + 0.5f) - label.size.width / 2f).coerceIn(plotLeft, size.width - label.size.width)
        drawText(label, topLeft = Offset(x, plotBottom + 4.dp.toPx()))
    }
}

private fun DrawScope.roundBar(x: Float, y: Float, w: Float, h: Float, top: Int, bottom: Int, alpha: Float) {
    if (h <= 0f) return
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(top).copy(alpha = alpha), Color(bottom).copy(alpha = alpha)), startY = y, endY = y + h),
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = CornerRadius(minOf(5.dp.toPx(), w / 2f)),
    )
}

/**
 * Time asleep per day. Tap or drag to select a day (the selected bar is highlighted and labelled);
 * the dashed line is the average of the days that have data.
 */
@Composable
fun DurationChart(
    series: List<DailySleep>,
    selected: Int?,
    palette: AppPalette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val mutedStyle = TextStyle(color = Color(palette.mutedText), fontSize = 11.sp)
    val boldStyle = TextStyle(color = Color(palette.text), fontSize = 12.sp)
    val axisHours = SleepMath.axisMaxHours(series.maxOfOrNull { it.totalMs } ?: 0)
    val withData = series.filter { it.totalMs > 0 }
    val averageHours = if (withData.isEmpty()) 0f else withData.sumOf { it.totalMs }.toFloat() / withData.size / 3_600_000f
    val dateFormat = rememberDayLabelFormat(series.size)
    val grow = remember(series) { Animatable(0f) }
    LaunchedEffect(series) { grow.animateTo(1f, tween(550)) }

    Canvas(modifier.dayPicker(series.size, onSelect)) {
        val left = LEFT_PAD.toPx()
        val top = TOP_PAD.toPx()
        val plotH = size.height - BOTTOM_PAD.toPx() - top
        val plotBottom = top + plotH
        for (h in 0..axisHours step 2) {
            val y = plotBottom - plotH * h / axisHours
            drawLine(Color(palette.divider), Offset(left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            val t = measurer.measure("${h}h", mutedStyle)
            drawText(t, topLeft = Offset(left - t.size.width - 4.dp.toPx(), y - t.size.height / 2f))
        }

        val slot = (size.width - left) / series.size
        val barW = (slot * 0.64f).coerceAtMost(40.dp.toPx())
        series.forEachIndexed { i, d ->
            val x = left + slot * i + (slot - barW) / 2f
            val h = ChartMath.barHeight(d.totalMs / 3_600_000f, axisHours.toFloat(), plotH) * grow.value
            val isSel = selected == i
            roundBar(x, plotBottom - h, barW, h, palette.dialStart, palette.dialEnd, if (selected == null || isSel) 1f else 0.5f)
            if (isSel) {
                drawRoundRect(
                    Color(palette.knob).copy(alpha = 0.18f),
                    Offset(left + slot * i, top - 4.dp.toPx()),
                    Size(slot, plotH + 4.dp.toPx()),
                    CornerRadius(6.dp.toPx()),
                )
                if (d.totalMs > 0) {
                    val t = measurer.measure(SleepMath.formatDuration(d.totalMs), boldStyle)
                    val lx = (x + barW / 2f - t.size.width / 2f).coerceIn(left, size.width - t.size.width)
                    drawText(t, topLeft = Offset(lx, (plotBottom - h - t.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
                }
            }
        }

        if (averageHours > 0f) {
            val y = plotBottom - plotH * averageHours / axisHours
            drawLine(
                Color(palette.accent),
                Offset(left, y),
                Offset(size.width, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx())),
            )
        }
        drawLabels(measurer, series.map { it.date }, dateFormat, mutedStyle, left, plotBottom)
    }
}

/**
 * When sleep started and ended each day: a floating bar per session on a clock axis (evening at the
 * top, morning below). Sharing [selected] with [DurationChart] keeps the two in step.
 */
@Composable
fun ScheduleChart(
    dates: List<LocalDate>,
    bars: List<NightBar>,
    selected: Int?,
    palette: AppPalette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val mutedStyle = TextStyle(color = Color(palette.mutedText), fontSize = 11.sp)
    val (lo, hi) = SleepMath.scheduleAxis(bars)
    val dateFormat = rememberDayLabelFormat(dates.size)
    val locale = LocalConfiguration.current.locales[0]
    val hourFormat = remember(locale) { DateTimeFormatter.ofPattern("h a", locale) }
    val grow = remember(bars) { Animatable(0f) }
    LaunchedEffect(bars) { grow.animateTo(1f, tween(550)) }
    val indexByDate = remember(dates) { dates.withIndex().associate { it.value to it.index } }

    Canvas(modifier.dayPicker(dates.size, onSelect)) {
        val left = LEFT_PAD.toPx()
        val top = TOP_PAD.toPx() / 2f
        val plotH = size.height - BOTTOM_PAD.toPx() - top
        val plotBottom = top + plotH
        fun y(offsetMin: Int) = top + plotH * (offsetMin - lo).toFloat() / (hi - lo)

        for (m in lo..hi step 120) {
            val yy = y(m)
            drawLine(Color(palette.divider), Offset(left, yy), Offset(size.width, yy), strokeWidth = 1.dp.toPx())
            val clock = SleepMath.offsetToClockMinute(m)
            val t = measurer.measure(LocalTime.of(clock / 60, clock % 60).format(hourFormat), mutedStyle)
            drawText(t, topLeft = Offset(left - t.size.width - 4.dp.toPx(), yy - t.size.height / 2f))
        }

        val slot = (size.width - left) / dates.size
        val barW = (slot * 0.5f).coerceAtMost(30.dp.toPx())
        if (selected != null) {
            drawRoundRect(
                Color(palette.knob).copy(alpha = 0.18f),
                Offset(left + slot * selected, top),
                Size(slot, plotH),
                CornerRadius(6.dp.toPx()),
            )
        }
        bars.forEach { b ->
            val i = indexByDate[b.date] ?: return@forEach
            val x = left + slot * i + (slot - barW) / 2f
            val y0 = y(b.startOffsetMin.coerceIn(lo, hi))
            val y1 = y(b.endOffsetMin.coerceIn(lo, hi))
            val h = (y1 - y0) * grow.value
            roundBar(x, y0, barW, h, palette.dialEnd, palette.dialStart, if (selected == null || selected == i) 1f else 0.5f)
        }
        drawLabels(measurer, dates, dateFormat, mutedStyle, left, plotBottom)
    }
}

/** Locale-aware "h:mm a" for a wall-clock minute of the day. */
fun clockText(minuteOfDay: Int, locale: Locale): String =
    LocalTime.of(minuteOfDay / 60, minuteOfDay % 60).format(DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(locale))
