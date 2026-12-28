package com.wellnoted.sleeptimer.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.timer.TimerMath
import kotlin.math.roundToInt


@Composable
fun SettingsScreen(store: TimerStore, status: SystemStatus, onBack: () -> Unit, onOpenAlarms: () -> Unit) {
    val context = LocalContext.current
    val settings by store.settings.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    var showLockExplainer by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(palette.background))
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color(palette.text))
            }
            Text(stringResource(R.string.settings), fontSize = 24.sp, color = Color(palette.text))
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            // Fade
            SwitchRow(
                title = stringResource(R.string.fade_title),
                subtitle = stringResource(R.string.fade_subtitle),
                checked = settings.fadeEnabled,
                onCheckedChange = { on -> store.updateSettings { it.copy(fadeEnabled = on) } },
            )
            Text(
                text = stringResource(R.string.fade_length, settings.fadeSeconds),
                color = if (settings.fadeEnabled) Color(palette.text) else Color(palette.mutedText),
                modifier = Modifier.padding(top = 4.dp),
            )
            Slider(
                value = settings.fadeSeconds.toFloat(),
                onValueChange = { v -> store.updateSettings { it.copy(fadeSeconds = (v / 5f).roundToInt() * 5) } },
                valueRange = TimerMath.MIN_FADE_SECONDS.toFloat()..TimerMath.MAX_FADE_SECONDS.toFloat(),
                steps = (TimerMath.MAX_FADE_SECONDS - TimerMath.MIN_FADE_SECONDS) / 5 - 1,
                enabled = settings.fadeEnabled,
            )
            Caption(stringResource(R.string.applies_next_timer))

            Divider()

            // Lock
            SwitchRow(
                title = stringResource(R.string.lock_title),
                subtitle = stringResource(R.string.lock_subtitle),
                checked = settings.lockEnabled,
                onCheckedChange = { on ->
                    when {
                        !on -> {
                            store.lockEnablePending = false
                            store.updateSettings { it.copy(lockEnabled = false) }
                        }
                        status.lockService -> store.updateSettings { it.copy(lockEnabled = true) }
                        else -> showLockExplainer = true
                    }
                },
            )
            if (settings.lockEnabled && !status.lockService) {
                Text(
                    text = stringResource(R.string.warning_lock_missing_long),
                    color = WarningColor,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                TextButton(onClick = { SystemScreens.openAccessibility(context) }) {
                    Text(stringResource(R.string.turn_on_lock_service))
                }
            }

            Divider()

            AppearanceSection(store, settings)

            Divider()

            CharacterSection(store, settings)

            Divider()

            SleepSection(store, settings, onOpenAlarms)

            Divider()

            // Permissions and status
            Text(
                stringResource(R.string.permissions_title),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            StatusRow(
                title = stringResource(R.string.status_lock),
                ok = status.lockService,
                okText = stringResource(R.string.status_on),
                badText = stringResource(R.string.status_off),
                onOpen = { SystemScreens.openAccessibility(context) },
            )
            Caption(stringResource(R.string.restricted_settings_hint))
            TextButton(onClick = { SystemScreens.openAppInfo(context) }) {
                Text(stringResource(R.string.open_app_info))
            }
            StatusRow(
                title = stringResource(R.string.status_notifications),
                ok = status.notifications,
                okText = stringResource(R.string.status_allowed),
                badText = stringResource(R.string.status_blocked),
                onOpen = { SystemScreens.openNotifications(context) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                StatusRow(
                    title = stringResource(R.string.status_exact_alarms),
                    ok = status.exactAlarms,
                    okText = stringResource(R.string.status_allowed),
                    badText = stringResource(R.string.status_not_allowed),
                    onOpen = { SystemScreens.openExactAlarms(context) },
                )
                if (!status.exactAlarms) Caption(stringResource(R.string.exact_alarms_hint))
            }
            StatusRow(
                title = stringResource(R.string.status_battery),
                ok = status.batteryUnrestricted,
                okText = stringResource(R.string.status_unrestricted),
                badText = stringResource(R.string.status_optimized),
                onOpen = { SystemScreens.openBatteryOptimization(context) },
            )
            Caption(stringResource(R.string.samsung_battery_hint))

            Divider()

            UpdateSection(store, settings)

            Divider()

            AdvancedSection(settings)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showLockExplainer) {
        LockExplainerDialog(
            dismissText = stringResource(R.string.cancel),
            onOpen = {
                showLockExplainer = false
                store.lockEnablePending = true
                SystemScreens.openAccessibility(context)
            },
            onDismiss = { showLockExplainer = false },
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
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

@Composable
private fun StatusRow(title: String, ok: Boolean, okText: String, badText: String, onOpen: () -> Unit) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(palette.text), fontSize = 16.sp)
            Text(if (ok) okText else badText, color = if (ok) GoodColor else WarningColor, fontSize = 14.sp)
        }
        TextButton(onClick = onOpen) { Text(stringResource(R.string.open)) }
    }
}

@Composable
private fun Caption(text: String) {
    val palette = LocalAppPalette.current
    Text(text, color = Color(palette.mutedText), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
}

@Composable
private fun Divider() {
    val palette = LocalAppPalette.current
    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Color(palette.divider))
}
