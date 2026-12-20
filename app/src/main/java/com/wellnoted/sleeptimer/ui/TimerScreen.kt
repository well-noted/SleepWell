package com.wellnoted.sleeptimer.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterPacks
import com.wellnoted.sleeptimer.data.SleepStore
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.service.SleepTracker
import com.wellnoted.sleeptimer.sleep.WakeSource
import com.wellnoted.sleeptimer.service.SleepTimerService
import com.wellnoted.sleeptimer.timer.TimerMath
import com.wellnoted.sleeptimer.timer.TimerState
import kotlinx.coroutines.delay

@Composable
fun TimerScreen(store: TimerStore, status: SystemStatus, onOpenSettings: () -> Unit, onOpenStats: () -> Unit) {
    val context = LocalContext.current
    val timer by store.timer.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()
    val sessions by SleepStore.get(context).sessions.collectAsStateWithLifecycle()
    // Tracking is on and the user hasn't said they're up yet.
    val sleeping = sessions.any { it.isOpen }
    // The companion can be woken by tapping it, but only if the chosen character has art for sleeping.
    val characterCanWake = settings.characterEnabled &&
        CharacterPacks.byId(settings.characterId)?.animFor(CharacterAnim.ASLEEP) != null
    var selected by rememberSaveable { mutableIntStateOf(settings.lastMinutes) }
    val running = timer as? TimerState.Running

    // Display-only clock; the service works from the stored end time, not from this.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(running != null) {
        while (running != null) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }

    fun startTimer() {
        store.updateSettings { it.copy(lastMinutes = selected) }
        SleepTimerService.start(context, selected)
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Start either way; without the permission the timer still runs, just without a visible notification.
        startTimer()
    }

    fun onStartPressed() {
        val needsAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !store.askedForNotifications
        if (needsAsk) {
            store.askedForNotifications = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startTimer()
        }
    }

    val palette = LocalAppPalette.current
    val textColor = Color(palette.text)
    Box(Modifier.fillMaxSize().background(Color(palette.background))) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 26.sp,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            if (settings.trackingEnabled) {
                TextButton(onClick = onOpenStats) { Text(stringResource(R.string.stats_open), color = textColor) }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = textColor)
            }
        }

        Spacer(Modifier.weight(1f))

        val remaining = running?.remainingMs(now) ?: 0L
        Dial(
            sweepFraction = if (running != null) TimerMath.sweepFraction(remaining) else selected / TimerMath.DIAL_MINUTES.toFloat(),
            minutes = selected,
            onMinutesChange = if (running == null) ({ selected = it }) else null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            BoxWithConstraints(contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                // Sized from the dial, not the font scale, so the digits always fit inside the ring.
                val big = with(density) { (maxWidth * if (running != null) 0.24f else 0.34f).toSp() }
                val small = with(density) { (maxWidth * 0.11f).toSp() }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (running != null) TimerMath.formatRemaining(remaining) else selected.toString(),
                        fontFamily = CondensedFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = big,
                        lineHeight = big,
                        color = textColor,
                        textAlign = TextAlign.Center,
                    )
                    if (running == null) {
                        Text(
                            text = stringResource(R.string.minutes_label),
                            fontFamily = CondensedFamily,
                            fontSize = small,
                            lineHeight = small,
                            color = textColor,
                        )
                    }
                }
            }
        }

        Warning(settings.lockEnabled, status, onOpenSettings)


        if (sleeping) {
            if (characterCanWake) {
                Text(
                    stringResource(R.string.wake_companion_hint),
                    color = textColor.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                )
            } else {
                Button(
                    onClick = { SleepTracker.endSession(context, WakeSource.MANUAL, skipUpcomingAlarm = true) },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text(stringResource(R.string.action_im_up_done), fontSize = 18.sp) }
            }
        }

        Spacer(Modifier.height(24.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // An empty slot the same size as +10 keeps the main button centred.
            Spacer(Modifier.size(width = 88.dp, height = 1.dp))
            if (running == null) {
                SquareButton(stringResource(R.string.start), Color(palette.button), onClick = ::onStartPressed) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color(palette.onButton), modifier = Modifier.size(56.dp))
                }
            } else {
                SquareButton(stringResource(R.string.stop), Color(palette.button), onClick = { SleepTimerService.stop(context) }) {
                    Canvas(Modifier.size(28.dp)) { drawRoundRect(Color(palette.onButton), cornerRadius = CornerRadius(4.dp.toPx())) }
                }
            }
            Box(Modifier.size(width = 88.dp, height = 56.dp), contentAlignment = Alignment.Center) {
                if (running != null) {
                    OutlinedButton(
                        onClick = { SleepTimerService.extend(context) },
                        border = BorderStroke(1.5.dp, textColor),
                    ) {
                        Text(stringResource(R.string.action_extend), color = textColor, fontSize = 18.sp)
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
    }
    if (settings.characterEnabled) FloatingCompanion(store, settings, running, now)
    }
}

@Composable
private fun SquareButton(label: String, color: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(color)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

@Composable
private fun Warning(lockEnabled: Boolean, status: SystemStatus, onOpenSettings: () -> Unit) {
    val text = when {
        lockEnabled && !status.lockService -> stringResource(R.string.warning_lock_missing)
        !status.exactAlarms -> stringResource(R.string.warning_exact_alarms)
        else -> return
    }
    Text(
        text = text,
        color = WarningColor,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(horizontal = 32.dp, vertical = 8.dp)
            .clickable(onClick = onOpenSettings)
            .padding(8.dp),
    )
}
