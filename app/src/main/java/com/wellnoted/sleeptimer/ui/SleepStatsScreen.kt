package com.wellnoted.sleeptimer.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.sleep.DailySleep
import com.wellnoted.sleeptimer.sleep.SleepMath
import com.wellnoted.sleeptimer.sleep.SleepSession
import com.wellnoted.sleeptimer.sleep.XlsxExport
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val RANGES = listOf(7, 30, 90)

@Composable
fun SleepStatsScreen(onBack: () -> Unit, onOpenNight: (Long) -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val palette = LocalAppPalette.current
    val text = Color(palette.text)
    val muted = Color(palette.mutedText)
    val store = remember { SleepStore.get(context) }
    val sessions by store.sessions.collectAsStateWithLifecycle()
    var days by rememberSaveable { mutableStateOf(7) }
    var tab by rememberSaveable { mutableStateOf("charts") }
    var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) } // epoch day
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var editingStart by rememberSaveable { mutableStateOf<Long?>(null) }

    val zone = remember { ZoneId.systemDefault() }
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zone)
    val series = remember(sessions, days) { SleepMath.dailySeries(sessions, today, days, now, zone) }
    val summary = remember(sessions, days) { SleepMath.summarize(sessions, today, days, now, zone) }
    val bars = remember(sessions, days) {
        val first = today.minusDays((days - 1).toLong())
        SleepMath.nightBars(sessions, now, zone).filter { it.date >= first && it.date <= today }
    }
    val completed = remember(sessions) {
        sessions.filter { !it.isOpen && SleepMath.isCountable(it, now) }.sortedByDescending { it.startedAt }
    }
    val tracking = sessions.any { it.isOpen }

    // Default to the most recent day with data; a stale selection (changed range) falls back to it too.
    val selectedIndex: Int? = series.indexOfFirst { it.date.toEpochDay() == selectedDay }.takeIf { it >= 0 }
        ?: series.indexOfLast { it.totalMs > 0 }.takeIf { it >= 0 }
    val timeFormat = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(palette.background))
            .safeDrawingPadding(),
    ) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = text)
            }
            Text(stringResource(R.string.stats_title), fontSize = 24.sp, color = text)
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            if (tracking) {
                Text(stringResource(R.string.stats_tracking_now), color = muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RANGES.forEach { d ->
                    FilterChip(selected = d == days, onClick = { days = d }, label = { Text(stringResource(R.string.stats_range_days, d)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                FilterChip(selected = tab == "charts", onClick = { tab = "charts" }, label = { Text(stringResource(R.string.stats_tab_charts), maxLines = 1, softWrap = false) })
                FilterChip(selected = tab == "table", onClick = { tab = "table" }, label = { Text(stringResource(R.string.stats_tab_table), maxLines = 1, softWrap = false) })
            }

            TextButton(onClick = { showAdd = true }, modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.stats_add_sleep))
            }

            if (completed.isEmpty()) {
                Text(stringResource(R.string.stats_empty), color = muted, fontSize = 15.sp, modifier = Modifier.padding(vertical = 32.dp))
            } else if (tab == "charts") {
                SectionTitle(stringResource(R.string.chart_duration_title))
                DurationChart(
                    series = series,
                    selected = selectedIndex,
                    palette = palette,
                    onSelect = { selectedDay = series[it].date.toEpochDay() },
                    modifier = Modifier.fillMaxWidth().height(210.dp).padding(top = 8.dp),
                )
                Text(stringResource(R.string.chart_hint), color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))

                selectedIndex?.let { i ->
                    DayDetailCard(series[i], sessions, zone, timeFormat, now, onOpenNight, onEdit = { editingStart = it })
                }

                SectionTitle(stringResource(R.string.chart_schedule_title))
                ScheduleChart(
                    dates = series.map { it.date },
                    bars = bars,
                    selected = selectedIndex,
                    palette = palette,
                    onSelect = { selectedDay = series[it].date.toEpochDay() },
                    modifier = Modifier.fillMaxWidth().height(230.dp).padding(top = 8.dp),
                )

                if (summary.nights > 0) {
                    SectionTitle(stringResource(R.string.stats_summary))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stat(stringResource(R.string.stat_average), SleepMath.formatDuration(summary.averageMs))
                        Stat(stringResource(R.string.stat_longest), SleepMath.formatDuration(summary.longestMs))
                        Stat(stringResource(R.string.stat_shortest), SleepMath.formatDuration(summary.shortestMs))
                        summary.averageStartMinuteOfDay?.let { Stat(stringResource(R.string.stat_asleep_at), clockText(it, locale)) }
                        summary.averageEndMinuteOfDay?.let { Stat(stringResource(R.string.stat_wake_at), clockText(it, locale)) }
                        summary.startSpreadMinutes?.let { Stat(stringResource(R.string.stat_regularity), stringResource(R.string.stat_regularity_value, it)) }
                        Stat(stringResource(R.string.stat_pickups), "%.1f".format(locale, summary.averagePickups))
                        Stat(stringResource(R.string.stat_snoozes), "%.1f".format(locale, summary.averageSnoozes))
                    }
                    Text(stringResource(R.string.stats_estimate_note), color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            } else {
                NightsTable(completed.filter { SleepMath.dayOf(it, now, zone) >= today.minusDays((days - 1).toLong()) }, zone, timeFormat, now, onOpenNight, onEdit = { editingStart = it })
            }

            if (completed.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Color(palette.divider))
                Text(stringResource(R.string.stats_export), color = text, fontSize = 18.sp)
                Text(stringResource(R.string.stats_export_hint), color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { export(context, sessions, zone, ExportFormat.XLSX) }) { Text("Excel") }
                    OutlinedButton(onClick = { export(context, sessions, zone, ExportFormat.CSV) }) { Text("CSV") }
                    OutlinedButton(onClick = { export(context, sessions, zone, ExportFormat.JSON) }) { Text("JSON") }
                }
                TextButton(onClick = { confirmClear = true }, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.stats_delete_all), color = WarningColor)
                }
            }
        }
    }

    if (showAdd) SleepEditDialog(store, null) { showAdd = false }
    editingStart?.let { id ->
        sessions.firstOrNull { it.id == id }?.let { s -> SleepEditDialog(store, s) { editingStart = null } }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.stats_delete_all_title)) },
            text = { Text(stringResource(R.string.stats_delete_body)) },
            confirmButton = { TextButton(onClick = { store.clear(); confirmClear = false }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    val palette = LocalAppPalette.current
    Text(title, color = Color(palette.text), fontSize = 18.sp, modifier = Modifier.padding(top = 20.dp))
}

@Composable
private fun Stat(label: String, value: String) {
    val palette = LocalAppPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(palette.mutedText), fontSize = 15.sp)
        Text(value, color = Color(palette.text), fontSize = 15.sp)
    }
}

/** The tapped day: its total, and each session as a row you can tap to open that night. */
@Composable
private fun DayDetailCard(
    day: DailySleep,
    sessions: List<SleepSession>,
    zone: ZoneId,
    timeFormat: DateTimeFormatter,
    now: Long,
    onOpenNight: (Long) -> Unit,
    onEdit: (Long) -> Unit,
) {
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val byId = remember(sessions) { sessions.associateBy { it.id } }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(palette.divider).copy(alpha = 0.5f))
            .padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)), color = Color(palette.text), fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (day.totalMs > 0) Text(SleepMath.formatDuration(day.totalMs), color = Color(palette.accent), fontSize = 18.sp)
        }
        if (day.sessionIds.isEmpty()) {
            Text(stringResource(R.string.stats_no_sleep_day), color = Color(palette.mutedText), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
        day.sessionIds.mapNotNull { byId[it] }.forEach { s ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenNight(s.id) }
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${timeOf(s.startedAt, zone, timeFormat)} – ${timeOf(s.endedAt ?: now, zone, timeFormat)}  ·  ${SleepMath.formatDuration(s.durationMs(now))}", color = Color(palette.text), fontSize = 15.sp)
                    Text(counts(s), color = Color(palette.mutedText), fontSize = 13.sp)
                }
                if (!s.isOpen) {
                    IconButton(onClick = { onEdit(s.id) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.sleep_edit_cd), tint = Color(palette.accent), modifier = Modifier.size(20.dp))
                    }
                }
                Text("›", color = Color(palette.accent), fontSize = 24.sp)
            }
        }
    }
}

@Composable
private fun counts(s: SleepSession): String {
    val parts = mutableListOf(stringResource(R.string.stats_pickups_count, s.pickups.size))
    if (s.snoozes > 0) parts += stringResource(R.string.stats_snoozes_count, s.snoozes)
    return parts.joinToString("  ·  ")
}

@Composable
private fun NightsTable(rows: List<SleepSession>, zone: ZoneId, timeFormat: DateTimeFormatter, now: Long, onOpenNight: (Long) -> Unit, onEdit: (Long) -> Unit) {
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM", locale) }
    Column(Modifier.padding(top = 12.dp)) {
        TableRow(
            listOf(
                stringResource(R.string.col_night), stringResource(R.string.col_asleep), stringResource(R.string.col_awake),
                stringResource(R.string.col_hours), stringResource(R.string.col_pickups), stringResource(R.string.col_snoozes),
            ),
            header = true,
            onClick = null,
            onEdit = null,
        )
        HorizontalDivider(color = Color(palette.divider))
        rows.forEach { s ->
            TableRow(
                listOf(
                    SleepMath.dayOf(s, now, zone).format(dateFormat),
                    timeOf(s.startedAt, zone, timeFormat),
                    timeOf(s.endedAt ?: now, zone, timeFormat),
                    SleepMath.formatDuration(s.durationMs(now)),
                    s.pickups.size.toString(),
                    s.snoozes.toString(),
                ),
                header = false,
                onClick = { onOpenNight(s.id) },
                onEdit = if (s.isOpen) null else ({ onEdit(s.id) }),
            )
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean, onClick: (() -> Unit)?, onEdit: (() -> Unit)?) {
    val palette = LocalAppPalette.current
    val weights = listOf(1.5f, 1.2f, 1.2f, 1.1f, 0.9f, 0.9f)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = if (header) 10.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cells.forEachIndexed { i, c ->
            Text(
                c,
                modifier = Modifier.weight(weights[i]),
                color = if (header) Color(palette.mutedText) else Color(palette.text),
                fontSize = if (header) 12.sp else 13.sp,
                maxLines = 1,
            )
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.sleep_edit_cd), tint = Color(palette.accent), modifier = Modifier.size(18.dp))
            }
        } else {
            Box(Modifier.width(36.dp))
        }
    }
}

private fun timeOf(ms: Long, zone: ZoneId, format: DateTimeFormatter): String =
    Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().format(format)

private enum class ExportFormat(val extension: String, val mime: String) {
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("csv", "text/csv"),
    JSON("json", "application/json"),
}

/** Writes the history to the app's cache and offers it to the system share sheet. */
private fun export(context: Context, sessions: List<SleepSession>, zone: ZoneId, format: ExportFormat) {
    val now = System.currentTimeMillis()
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "sleepwell-sleep-${LocalDate.now(zone)}.${format.extension}")
    when (format) {
        ExportFormat.XLSX -> file.writeBytes(XlsxExport.build(sessions, now, zone))
        ExportFormat.CSV -> file.writeText(SleepMath.toCsv(sessions, now, zone))
        ExportFormat.JSON -> file.writeText(SleepMath.toJson(sessions, now, zone))
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = format.mime
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.stats_export)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
