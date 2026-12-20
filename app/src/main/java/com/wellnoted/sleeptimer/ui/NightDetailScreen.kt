package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.sleep.SleepMath
import com.wellnoted.sleeptimer.sleep.SleepSession
import com.wellnoted.sleeptimer.sleep.WakeSource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Everything recorded for one night: times, how it ended, and when the phone was picked up. */
@Composable
fun NightDetailScreen(sessionId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val store = remember { SleepStore.get(context) }
    val sessions by store.sessions.collectAsStateWithLifecycle()
    var currentId by rememberSaveable(sessionId) { mutableStateOf(sessionId) }
    val session = sessions.firstOrNull { it.id == currentId }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showEdit by rememberSaveable { mutableStateOf(false) }
    val zone = remember { ZoneId.systemDefault() }
    val now = System.currentTimeMillis()
    val timeFormat = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    val text = Color(palette.text)
    val muted = Color(palette.mutedText)

    Column(Modifier.fillMaxSize().background(Color(palette.background)).safeDrawingPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = text)
            }
            Text(stringResource(R.string.night_title), fontSize = 24.sp, color = text, modifier = Modifier.weight(1f))
            if (session != null && !session.isOpen) {
                IconButton(onClick = { showEdit = true }) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.sleep_edit_cd), tint = Color(palette.accent))
                }
            }
        }
        if (session == null) {
            Text(stringResource(R.string.night_missing), color = muted, modifier = Modifier.padding(24.dp))
            return@Column
        }
        fun t(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().format(timeFormat)
        val end = session.endedAt ?: now

        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                SleepMath.dayOf(session, now, zone).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)),
                color = muted,
                fontSize = 15.sp,
            )
            Text(SleepMath.formatDuration(session.durationMs(now)), color = Color(palette.accent), fontSize = 52.sp)
            if (session.isOpen) Text(stringResource(R.string.night_in_progress), color = muted, fontSize = 14.sp)

            NightTimeline(session, now, palette.dialStart, palette.dialEnd, palette.text, Modifier.fillMaxWidth().height(64.dp).padding(top = 16.dp))
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t(session.startedAt), color = muted, fontSize = 12.sp)
                Text(t(end), color = muted, fontSize = 12.sp)
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Color(palette.divider))
            Fact(stringResource(R.string.night_fell_asleep), t(session.startedAt))
            Fact(stringResource(R.string.night_woke_up), if (session.isOpen) "—" else t(end))
            Fact(stringResource(R.string.night_woke_by), wakeSourceText(session.wakeSource))
            session.timerMinutes?.let { Fact(stringResource(R.string.night_timer), stringResource(R.string.night_minutes, it)) }
            Fact(stringResource(R.string.night_pickups), session.pickups.size.toString())
            Fact(stringResource(R.string.night_snoozes), session.snoozes.toString())

            if (session.pickups.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Color(palette.divider))
                Text(stringResource(R.string.night_pickup_times), color = text, fontSize = 18.sp)
                session.pickups.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t(p), color = text, fontSize = 15.sp)
                        Text(stringResource(R.string.night_into_sleep, SleepMath.formatDuration(p - session.startedAt)), color = muted, fontSize = 14.sp)
                    }
                }
            }

            Text(stringResource(R.string.stats_estimate_note), color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 20.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!session.isOpen) {
                    TextButton(onClick = { showEdit = true }) { Text(stringResource(R.string.stats_edit_sleep)) }
                }
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.stats_delete_one_title), color = WarningColor)
                }
            }
        }
    }

    // Editing the start changes the session's id, so follow it to keep showing this night.
    if (showEdit && session != null) SleepEditDialog(store, session, onSaved = { currentId = it }) { showEdit = false }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.stats_delete_one_title)) },
            text = { Text(stringResource(R.string.stats_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(currentId)
                    confirmDelete = false
                    onBack()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun wakeSourceText(source: WakeSource?): String = stringResource(
    when (source) {
        WakeSource.ALARM -> R.string.wake_by_alarm
        WakeSource.MANUAL -> R.string.wake_by_manual
        WakeSource.TIMEOUT -> R.string.wake_by_timeout
        WakeSource.SUPERSEDED -> R.string.wake_by_superseded
        null -> R.string.wake_by_none
    },
)

@Composable
private fun Fact(label: String, value: String) {
    val palette = LocalAppPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(palette.mutedText), fontSize = 15.sp)
        Text(value, color = Color(palette.text), fontSize = 15.sp)
    }
}

/** The night as one bar from falling asleep to waking, with a tick wherever the phone was picked up. */
@Composable
private fun NightTimeline(s: SleepSession, now: Long, start: Int, end: Int, tick: Int, modifier: Modifier) {
    val total = (s.endedAt ?: now) - s.startedAt
    Canvas(modifier) {
        val barH = 28.dp.toPx()
        val y = (size.height - barH) / 2f
        drawRoundRect(Brush.horizontalGradient(listOf(Color(start), Color(end))), Offset(0f, y), Size(size.width, barH), CornerRadius(10.dp.toPx()))
        if (total > 0) {
            s.pickups.forEach { p ->
                val x = size.width * ((p - s.startedAt).toFloat() / total).coerceIn(0f, 1f)
                drawLine(Color(tick), Offset(x, y - 6.dp.toPx()), Offset(x, y + barH + 6.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
        }
    }
}
