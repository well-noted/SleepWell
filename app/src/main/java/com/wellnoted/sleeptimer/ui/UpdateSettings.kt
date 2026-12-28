package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.Settings
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.timer.TimerState
import com.wellnoted.sleeptimer.update.UpdateState
import com.wellnoted.sleeptimer.update.Updater

/** Installing restarts the app, so it is only offered when no timer is running and no night is being tracked. */
@Composable
private fun appIsIdle(store: TimerStore): Boolean {
    val timer by store.timer.collectAsStateWithLifecycle()
    val sessions by SleepStore.get(LocalContext.current).sessions.collectAsStateWithLifecycle()
    return timer !is TimerState.Running && sessions.none { it.isOpen }
}

@Composable
fun UpdateSection(store: TimerStore, settings: Settings) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val state by Updater.state.collectAsStateWithLifecycle()
    val idle = appIsIdle(store)

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.updates_title), color = Color(palette.text), fontSize = 18.sp)
            Text(stringResource(R.string.updates_subtitle), color = Color(palette.mutedText), fontSize = 14.sp)
        }
        Switch(
            checked = settings.updatesEnabled,
            onCheckedChange = { on ->
                store.updateSettings { it.copy(updatesEnabled = on) }
                if (on) Updater.check(context)
            },
        )
    }
    if (!settings.updatesEnabled) return

    val status = when (val s = state) {
        UpdateState.Idle -> null
        UpdateState.Checking -> stringResource(R.string.updates_checking)
        UpdateState.UpToDate -> stringResource(R.string.updates_none)
        UpdateState.Downloading -> stringResource(R.string.updates_downloading)
        is UpdateState.Ready -> stringResource(R.string.updates_ready, s.version)
        UpdateState.Failed -> stringResource(R.string.updates_failed)
    }
    if (status != null) Text(status, color = Color(palette.text), fontSize = 14.sp)
    val ready = state as? UpdateState.Ready
    if (ready == null) {
        TextButton(onClick = { Updater.check(context) }) { Text(stringResource(R.string.updates_check_now)) }
    } else if (idle) {
        TextButton(onClick = { Updater.install(context, ready) }) { Text(stringResource(R.string.updates_install)) }
    } else {
        Text(stringResource(R.string.updates_wait), color = Color(palette.mutedText), fontSize = 13.sp)
    }
}

/** Offers a downloaded update, once each time the app is opened afresh. */
@Composable
fun UpdatePrompt(store: TimerStore) {
    val context = LocalContext.current
    val settings by store.settings.collectAsStateWithLifecycle()
    val state by Updater.state.collectAsStateWithLifecycle()
    var dismissed by rememberSaveable { mutableStateOf(false) }
    val idle = appIsIdle(store)
    val ready = state as? UpdateState.Ready ?: return
    if (!settings.updatesEnabled || !idle || dismissed) return

    AlertDialog(
        onDismissRequest = { dismissed = true },
        title = { Text(stringResource(R.string.updates_ready, ready.version)) },
        text = { Text(stringResource(R.string.updates_prompt)) },
        confirmButton = {
            TextButton(onClick = {
                dismissed = true
                Updater.install(context, ready)
            }) { Text(stringResource(R.string.updates_install)) }
        },
        dismissButton = { TextButton(onClick = { dismissed = true }) { Text(stringResource(R.string.updates_later)) } },
    )
}
