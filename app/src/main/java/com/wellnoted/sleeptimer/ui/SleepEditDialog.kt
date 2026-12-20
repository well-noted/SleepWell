package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.sleep.SleepMath
import com.wellnoted.sleeptimer.sleep.SleepSession
import com.wellnoted.sleeptimer.sleep.WakeSource
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private const val STEP_MIN = 5
private const val BASE_WINDOW_MIN = 20 * 60 // 6 pm the evening before .. 2 pm on the picked day

/**
 * Add a sleep block ([existing] == null) or edit one. Pick the day you woke up on a calendar, then
 * drag the two handles over the night (6 pm the evening before until 2 pm; the strip widens when an
 * existing session falls outside that). Editing keeps pickups, snoozes and timer length; only the two
 * times change. Rejections from the store are shown inline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepEditDialog(store: SleepStore, existing: SleepSession?, onSaved: (newId: Long) -> Unit = {}, onDismiss: () -> Unit) {
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    fun toLdt(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDateTime().withSecond(0).withNano(0)

    val initialEnd = remember {
        if (existing != null) toLdt(existing.endedAt ?: System.currentTimeMillis())
        else toLdt(System.currentTimeMillis()).let { it.withMinute(it.minute / STEP_MIN * STEP_MIN) }
    }
    val initialStart = remember { if (existing != null) toLdt(existing.startedAt) else initialEnd.minusHours(8) }
    val initialDay = remember { initialEnd.toLocalDate().let { if (it.isAfter(today)) today else it } }

    // Strip geometry in minutes. Offsets are measured from 6 pm the evening before the initial day, and the
    // strip is widened (whole hours) so an existing session outside the usual 6 pm..2 pm range still fits.
    val geometry = remember {
        val anchor = initialDay.minusDays(1).atTime(18, 0)
        val sOff = Duration.between(anchor, initialStart).toMinutes().toInt()
        val eOff = Duration.between(anchor, initialEnd).toMinutes().toInt()
        val before = if (sOff < 0) ceil(-sOff / 60.0).toInt() * 60 else 0
        val total = max(BASE_WINDOW_MIN, ceil(eOff / 60.0).toInt() * 60) + before
        Triple(before, total, intArrayOf(sOff + before, eOff + before))
    }
    val before = geometry.first
    val total = geometry.second

    var startVal by remember { mutableFloatStateOf(geometry.third[0].toFloat().coerceIn(0f, total.toFloat())) }
    var endVal by remember { mutableFloatStateOf(geometry.third[1].toFloat().coerceIn(0f, total.toFloat())) }
    var error by remember { mutableStateOf<SleepStore.SaveError?>(null) }

    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = initialDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = remember(today) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
            }
        },
    )
    val day: LocalDate = dateState.selectedDateMillis
        ?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() } ?: initialDay

    val origin: LocalDateTime = day.minusDays(1).atTime(18, 0).minusMinutes(before.toLong())
    val startAt = origin.plusMinutes(startVal.roundToInt().toLong())
    val endAt = origin.plusMinutes(endVal.roundToInt().toLong())

    val timeFmt = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    val dayFmt = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val muted = Color(palette.mutedText)
    val accent = Color(palette.accent)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.stats_add_sleep else R.string.stats_edit_sleep)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sleep_edit_pick_day), color = muted, fontSize = 13.sp)
                DatePicker(
                    state = dateState,
                    title = null,
                    headline = null,
                    showModeToggle = false,
                    colors = DatePickerDefaults.colors(
                        containerColor = Color.Transparent,
                        selectedDayContainerColor = accent,
                    ),
                )
                Text(stringResource(R.string.sleep_edit_pick_span), color = muted, fontSize = 13.sp)
                Text(
                    "${startAt.format(timeFmt)} → ${endAt.format(timeFmt)}, " +
                        SleepMath.formatDuration(Duration.between(startAt, endAt).toMillis().coerceAtLeast(0)),
                    color = Color(palette.text),
                    fontSize = 20.sp,
                )
                Text(
                    "${startAt.toLocalDate().format(dayFmt)} → ${endAt.toLocalDate().format(dayFmt)}",
                    color = muted,
                    fontSize = 12.sp,
                )
                RangeSlider(
                    value = startVal..endVal,
                    onValueChange = { r ->
                        // Snap only the handle being dragged, so an untouched odd minute is preserved.
                        fun snap(v: Float) = (v / STEP_MIN).roundToInt() * STEP_MIN.toFloat()
                        if (r.start != startVal) startVal = snap(r.start)
                        if (r.endInclusive != endVal) endVal = snap(r.endInclusive)
                        error = null
                    },
                    valueRange = 0f..total.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color(palette.divider),
                    ),
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val stripStart = origin
                    val stripEnd = origin.plusMinutes(total.toLong())
                    Text(stripStart.toLocalTime().format(timeFmt), color = muted, fontSize = 12.sp)
                    Text(stripEnd.toLocalTime().format(timeFmt), color = muted, fontSize = 12.sp)
                }
                error?.let {
                    Text(
                        stringResource(
                            when (it) {
                                SleepStore.SaveError.END_BEFORE_START -> R.string.sleep_edit_err_order
                                SleepStore.SaveError.IN_FUTURE -> R.string.sleep_edit_err_future
                                SleepStore.SaveError.TOO_LONG -> R.string.sleep_edit_err_long
                                SleepStore.SaveError.OVERLAP -> R.string.sleep_edit_err_overlap
                            },
                        ),
                        color = WarningColor,
                        fontSize = 14.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = startAt.atZone(zone).toInstant().toEpochMilli()
                val e = endAt.atZone(zone).toInstant().toEpochMilli()
                val result = if (existing == null) {
                    store.add(SleepSession(startedAt = s, endedAt = e, wakeSource = WakeSource.MANUAL))
                } else {
                    store.replace(existing.startedAt, existing.copy(startedAt = s, endedAt = e))
                }
                if (result == null) {
                    onSaved(s)
                    onDismiss()
                } else {
                    error = result
                }
            }) { Text(stringResource(R.string.sleep_edit_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
