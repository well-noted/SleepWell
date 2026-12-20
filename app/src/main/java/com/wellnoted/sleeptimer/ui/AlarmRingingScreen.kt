package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterPacks
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.service.WakeAlarmService
import com.wellnoted.sleeptimer.sleep.WakeAlarmMath
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Full-screen wake-up alarm, shown over the lock screen and whenever the app is opened while the
 * alarm rings (for example by tapping its notification). Snooze and Dismiss both work from here.
 */
@Composable
fun AlarmRingingScreen(store: TimerStore) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val settings by store.settings.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val time = remember(now / 60_000, locale) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
            .format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(palette.background))
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(24.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time, fontFamily = CondensedFamily, fontWeight = FontWeight.Medium, fontSize = 88.sp, color = Color(palette.text))
            Text(stringResource(R.string.wake_text), fontSize = 22.sp, color = Color(palette.mutedText))
        }

        val pack = if (settings.characterEnabled) CharacterPacks.byId(settings.characterId) else null
        val anim = pack?.animFor(CharacterAnim.ALARM_WAKE)
        if (pack != null && anim != null) {
            CharacterView(packId = pack.id, anim = anim, modifier = Modifier.fillMaxWidth().height(220.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { WakeAlarmService.dismiss(context) },
                modifier = Modifier.fillMaxWidth().height(72.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(palette.button), contentColor = Color(palette.onButton)),
            ) { Text(stringResource(R.string.action_dismiss), fontSize = 22.sp) }
            OutlinedButton(
                onClick = { WakeAlarmService.snooze(context) },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                border = BorderStroke(1.5.dp, Color(palette.text)),
            ) {
                Text(
                    stringResource(R.string.alarm_snooze_minutes, WakeAlarmMath.SNOOZE_MINUTES),
                    fontSize = 18.sp,
                    color = Color(palette.text),
                )
            }
        }
    }
}
