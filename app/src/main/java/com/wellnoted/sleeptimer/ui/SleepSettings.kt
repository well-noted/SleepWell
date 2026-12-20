package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.AlarmStore
import com.wellnoted.sleeptimer.data.Settings
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.service.SleepTracker
import com.wellnoted.sleeptimer.sleep.AlarmSchedule
import com.wellnoted.sleeptimer.sleep.WakeAlarmMath
import com.wellnoted.sleeptimer.sleep.WakeMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/** Optional sleep tracking, a link to the alarms, and how every alarm wakes you. */
@Composable
fun SleepSection(store: TimerStore, settings: Settings, onOpenAlarms: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val alarms by AlarmStore.get(context).alarms.collectAsStateWithLifecycle()

    Text(
        stringResource(R.string.sleep_title),
        color = MaterialTheme.colorScheme.primary,
        fontSize = 14.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )

    ToggleRow(
        title = stringResource(R.string.tracking_setting_title),
        subtitle = stringResource(R.string.tracking_setting_subtitle),
        checked = settings.trackingEnabled,
        onCheckedChange = { on ->
            store.updateSettings { it.copy(trackingEnabled = on) }
            if (!on) SleepTracker.onTrackingDisabled(context)
        },
    )

    val zone = ZoneId.systemDefault()
    val next = AlarmSchedule.nextAlarm(alarms, System.currentTimeMillis(), zone)
    val summary = when {
        alarms.isEmpty() -> stringResource(R.string.alarms_summary_none)
        next == null -> stringResource(R.string.alarms_summary_all_off, alarms.size)
        else -> {
            val at = Instant.ofEpochMilli(next.second).atZone(zone)
            stringResource(
                R.string.alarms_summary_next,
                alarms.count { it.enabled },
                at.format(DateTimeFormatter.ofPattern("EEE", locale)),
                at.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)),
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAlarms)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.alarms_title), color = Color(palette.text), fontSize = 18.sp)
            Text(summary, color = Color(palette.mutedText), fontSize = 14.sp)
        }
        Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 24.sp)
    }

    Text(stringResource(R.string.wake_mode_title), color = Color(palette.text), fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
    WakeMode.entries.forEach { mode ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { store.updateSettings { it.copy(wakeMode = mode) } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = settings.wakeMode == mode, onClick = { store.updateSettings { it.copy(wakeMode = mode) } })
            Text(
                stringResource(
                    when (mode) {
                        WakeMode.SOUND_AND_VIBRATE -> R.string.wake_mode_both
                        WakeMode.SOUND -> R.string.wake_mode_sound
                        WakeMode.VIBRATE -> R.string.wake_mode_vibrate
                    },
                ),
                color = Color(palette.text),
                fontSize = 16.sp,
            )
        }
    }
    if (settings.wakeMode.plays) {
        Text(
            stringResource(R.string.wake_volume, settings.wakeVolumePercent),
            color = Color(palette.text),
            fontSize = 16.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        Slider(
            value = settings.wakeVolumePercent.toFloat(),
            onValueChange = { v -> store.updateSettings { it.copy(wakeVolumePercent = (v / 5f).roundToInt() * 5) } },
            valueRange = WakeAlarmMath.MIN_VOLUME_PERCENT.toFloat()..WakeAlarmMath.MAX_VOLUME_PERCENT.toFloat(),
        )
        Text(stringResource(R.string.wake_volume_hint), color = Color(palette.mutedText), fontSize = 13.sp)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(palette.text), fontSize = 18.sp)
            Text(subtitle, color = Color(palette.mutedText), fontSize = 14.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
