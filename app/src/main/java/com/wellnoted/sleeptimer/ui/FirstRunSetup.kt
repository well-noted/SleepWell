package com.wellnoted.sleeptimer.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.TimerStore

/**
 * On first launch, walks through every permission in turn: notifications, exact alarms, battery
 * optimization, then the optional lock service. Each step that opens another screen advances
 * when the app comes back to the front; steps already granted are skipped.
 */
@Composable
fun FirstRunSetup(store: TimerStore) {
    val context = LocalContext.current
    var showLockStep by rememberSaveable { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LifecycleResumeEffect(Unit) {
        if (!showLockStep) {
            when (nextStep(context, store)) {
                SetupStep.NOTIFICATIONS -> {
                    store.askedForNotifications = true
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                SetupStep.EXACT_ALARMS -> SystemScreens.openExactAlarms(context)
                SetupStep.BATTERY -> SystemScreens.openBatteryOptimization(context)
                SetupStep.LOCK -> showLockStep = true
                null -> Unit
            }
        }
        onPauseOrDispose { }
    }

    if (showLockStep) {
        LockExplainerDialog(
            dismissText = stringResource(R.string.not_now),
            onOpen = {
                showLockStep = false
                store.lockEnablePending = true
                SystemScreens.openAccessibility(context)
            },
            onDismiss = { showLockStep = false },
        )
    }
}

private enum class SetupStep { NOTIFICATIONS, EXACT_ALARMS, BATTERY, LOCK }

/** Marks the returned step as done before it runs, so coming back moves on to the next one. */
private fun nextStep(context: Context, store: TimerStore): SetupStep? {
    val status = SystemStatus.read(context)
    while (store.setupStep < SetupStep.entries.size) {
        val step = SetupStep.entries[store.setupStep]
        store.setupStep += 1
        val needed = when (step) {
            SetupStep.NOTIFICATIONS -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.notifications
            SetupStep.EXACT_ALARMS -> !status.exactAlarms
            SetupStep.BATTERY -> !status.batteryUnrestricted
            SetupStep.LOCK -> !status.lockService
        }
        if (needed) return step
    }
    return null
}

@Composable
fun LockExplainerDialog(dismissText: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_dialog_title)) },
        text = { Text(stringResource(R.string.lock_dialog_text)) },
        confirmButton = {
            TextButton(onClick = onOpen) { Text(stringResource(R.string.lock_dialog_open)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText) }
        },
    )
}
