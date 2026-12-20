package com.wellnoted.sleeptimer.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.AlarmStore
import com.wellnoted.sleeptimer.service.WakeAlarm
import com.wellnoted.sleeptimer.sleep.AlarmEntry
import com.wellnoted.sleeptimer.sleep.AlarmSchedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

/** All wake-up alarms: add, switch on or off, pick days, time, label and tone, or skip the next ring. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val store = remember { AlarmStore.get(context) }
    val alarms by store.alarms.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }
    var timeFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var toneFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val zone = remember { ZoneId.systemDefault() }
    val text = Color(palette.text)
    val muted = Color(palette.mutedText)
    val timeFormat = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }

    fun change(id: Long, f: (AlarmEntry) -> AlarmEntry) {
        store.change(id, f)
        WakeAlarm.sync(context)
    }

    val tonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = toneFor
        if (id != null && result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            change(id) { it.copy(toneUri = uri?.toString()) } // no URI back means the default alarm sound
        }
    }
    val pickToneTitle = stringResource(R.string.wake_tone)

    val now = System.currentTimeMillis()
    val next = AlarmSchedule.nextAlarm(alarms, now, zone)

    Column(Modifier.fillMaxSize().background(Color(palette.background)).safeDrawingPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = text)
            }
            Text(stringResource(R.string.alarms_title), fontSize = 24.sp, color = text)
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (next == null) {
                    stringResource(R.string.alarms_none_on)
                } else {
                    val at = Instant.ofEpochMilli(next.second).atZone(zone)
                    stringResource(
                        R.string.alarms_next,
                        at.format(DateTimeFormatter.ofPattern("EEE", locale)),
                        at.toLocalTime().format(timeFormat),
                    )
                },
                color = muted,
                fontSize = 14.sp,
            )

            alarms.forEach { entry ->
                val isExpanded = expanded == entry.id
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(palette.divider).copy(alpha = 0.45f))
                        .clickable { expanded = if (isExpanded) null else entry.id }
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                LocalTime.of(entry.hour, entry.minute).format(timeFormat),
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Light,
                                color = if (entry.enabled) text else muted,
                                modifier = Modifier.clickable { timeFor = entry.id },
                            )
                            Text(
                                listOf(entry.label.takeIf { it.isNotBlank() }, daysSummary(entry.days, locale)).filterNotNull().joinToString("  ·  "),
                                fontSize = 14.sp,
                                color = muted,
                            )
                        }
                        Switch(checked = entry.enabled, onCheckedChange = { on -> change(entry.id) { it.copy(enabled = on, skippedTrigger = 0L) } })
                    }

                    DayToggles(entry.days, locale, Modifier.padding(top = 10.dp)) { day ->
                        change(entry.id) { e -> e.copy(days = if (day in e.days) e.days - day else e.days + day, skippedTrigger = 0L) }
                    }

                    if (isExpanded) {
                        OutlinedTextField(
                            value = entry.label,
                            onValueChange = { v -> change(entry.id) { it.copy(label = v.take(40)) } },
                            label = { Text(stringResource(R.string.alarm_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                        val toneName = remember(entry.toneUri) {
                            val uri = entry.toneUri?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                            runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
                        } ?: stringResource(R.string.wake_tone_default)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    toneFor = entry.id
                                    tonePicker.launch(
                                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pickToneTitle)
                                            putExtra(
                                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                                entry.toneUri?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                                            )
                                        },
                                    )
                                }
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.wake_tone), color = text, fontSize = 16.sp)
                            Text(toneName, color = Color(palette.accent), fontSize = 16.sp, maxLines = 1)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (next != null && next.first.id == entry.id) {
                                TextButton(onClick = { WakeAlarm.skip(context, entry.id, next.second) }) { Text(stringResource(R.string.alarm_skip_next)) }
                            }
                            Box(Modifier.weight(1f))
                            TextButton(onClick = { deleteId = entry.id }) { Text(stringResource(R.string.delete), color = WarningColor) }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val e = store.add(7, 0)
                    WakeAlarm.sync(context)
                    expanded = e.id
                    timeFor = e.id
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.alarm_add)) }
            Text(stringResource(R.string.alarms_hint), color = muted, fontSize = 13.sp)
        }
    }

    timeFor?.let { id ->
        val entry = alarms.firstOrNull { it.id == id }
        if (entry == null) {
            timeFor = null
        } else {
            val state = rememberTimePickerState(entry.hour, entry.minute, DateFormat.is24HourFormat(context))
            AlertDialog(
                onDismissRequest = { timeFor = null },
                text = { TimePicker(state = state) },
                confirmButton = {
                    TextButton(onClick = {
                        change(id) { it.copy(hour = state.hour, minute = state.minute, enabled = true, skippedTrigger = 0L) }
                        timeFor = null
                    }) { Text(stringResource(R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { timeFor = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }

    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(stringResource(R.string.alarm_delete_title)) },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(id)
                    WakeAlarm.sync(context)
                    if (expanded == id) expanded = null
                    deleteId = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun DayToggles(selected: Set<DayOfWeek>, locale: Locale, modifier: Modifier, onToggle: (DayOfWeek) -> Unit) {
    val palette = LocalAppPalette.current
    val first = WeekFields.of(locale).firstDayOfWeek
    val ordered = generateSequence(first) { it.plus(1) }.take(7).toList()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        ordered.forEach { day ->
            val on = day in selected
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (on) Color(palette.accent) else Color.Transparent)
                    .clickable { onToggle(day) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, locale),
                    color = if (on) Color(palette.onAccent) else Color(palette.mutedText),
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
fun daysSummary(days: Set<DayOfWeek>, locale: Locale): String = when {
    days.isEmpty() -> stringResource(R.string.days_once)
    days.size == 7 -> stringResource(R.string.days_every_day)
    days == WEEKDAYS -> stringResource(R.string.days_weekdays)
    days == WEEKEND -> stringResource(R.string.days_weekends)
    else -> {
        val first = WeekFields.of(locale).firstDayOfWeek
        generateSequence(first) { it.plus(1) }.take(7).filter { it in days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}
