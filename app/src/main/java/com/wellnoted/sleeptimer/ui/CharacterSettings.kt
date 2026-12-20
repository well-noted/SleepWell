package com.wellnoted.sleeptimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.character.CharacterAnim
import com.wellnoted.sleeptimer.character.CharacterPack
import com.wellnoted.sleeptimer.character.CharacterPacks
import com.wellnoted.sleeptimer.data.Settings
import com.wellnoted.sleeptimer.data.TimerStore

/** Turns the companion character on and lets the user choose which one. */
@Composable
fun CharacterSection(store: TimerStore, settings: Settings) {
    val palette = LocalAppPalette.current
    Text(
        stringResource(R.string.character_title),
        color = MaterialTheme.colorScheme.primary,
        fontSize = 14.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.character_show), color = Color(palette.text), fontSize = 18.sp)
            Text(stringResource(R.string.character_show_subtitle), color = Color(palette.mutedText), fontSize = 14.sp)
        }
        Switch(checked = settings.characterEnabled, onCheckedChange = { on -> store.updateSettings { it.copy(characterEnabled = on) } })
    }
    if (settings.characterEnabled) OverlayToggle(store, settings)
    if (settings.characterEnabled && CharacterPacks.all.size > 1) {
        val current = CharacterPacks.byId(settings.characterId)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CharacterPacks.all.forEach { pack ->
                FilterChip(
                    selected = pack.id == current?.id,
                    onClick = { store.updateSettings { it.copy(characterId = pack.id) } },
                    label = { Text(pack.displayName) },
                )
            }
        }
    }
}

/**
 * Switch for the over-other-apps companion. Android makes the user grant "Display over other apps" in
 * its own settings screen, so turning it on without that opens the screen, and the switch finishes
 * turning on when they come back having granted it.
 */
@Composable
private fun OverlayToggle(store: TimerStore, settings: Settings) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    var pending by rememberSaveable { mutableStateOf(false) }
    var granted by remember { mutableStateOf(android.provider.Settings.canDrawOverlays(context)) }

    LifecycleResumeEffect(Unit) {
        granted = android.provider.Settings.canDrawOverlays(context)
        if (pending && granted) {
            pending = false
            store.updateSettings { it.copy(overlayEnabled = true) }
        }
        onPauseOrDispose { }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.overlay_title), color = Color(palette.text), fontSize = 18.sp)
            Text(stringResource(R.string.overlay_subtitle), color = Color(palette.mutedText), fontSize = 14.sp)
            if (settings.overlayEnabled && !granted) {
                Text(stringResource(R.string.overlay_needs_permission), color = WarningColor, fontSize = 13.sp)
            }
        }
        Switch(
            checked = settings.overlayEnabled,
            onCheckedChange = { on ->
                when {
                    !on -> store.updateSettings { it.copy(overlayEnabled = false) }
                    granted -> store.updateSettings { it.copy(overlayEnabled = true) }
                    else -> {
                        pending = true
                        context.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + context.packageName),
                            ),
                        )
                    }
                }
            },
        )
    }
}

/** Collapsed by default: tools for checking the artwork. Not meant for everyday use. */
@Composable
fun AdvancedSection(settings: Settings) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(stringResource(if (open) R.string.advanced_hide else R.string.advanced_show))
    }
    if (open) CharacterDebugPreview(CharacterPacks.byId(settings.characterId))
}

@Composable
private fun CharacterDebugPreview(pack: CharacterPack?) {
    val palette = LocalAppPalette.current
    val muted = Color(palette.mutedText)
    if (pack == null) {
        Text(stringResource(R.string.debug_no_pack), color = muted, fontSize = 14.sp)
        return
    }
    var animKey by rememberSaveable { mutableStateOf(pack.animations.firstOrNull()?.key ?: CharacterAnim.IDLE.key) }
    val anim = CharacterAnim.entries.first { it.key == animKey }
    var speed by remember { mutableFloatStateOf(1f) }
    var loop by rememberSaveable { mutableStateOf(true) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(1) }
    var replay by remember { mutableIntStateOf(0) }
    var shownFrame by remember { mutableIntStateOf(1) }
    var breathing by rememberSaveable { mutableStateOf(true) }
    var crossfade by rememberSaveable { mutableStateOf(true) }
    var inBetweens by rememberSaveable { mutableStateOf(true) }

    Text(stringResource(R.string.debug_title, pack.displayName), color = Color(palette.text), fontSize = 18.sp)
    Text(stringResource(R.string.debug_hint), color = muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CharacterAnim.entries.forEach { a ->
            val available = a in pack.animations
            FilterChip(
                selected = a == anim,
                enabled = available,
                onClick = { animKey = a.key; paused = false; step = 1; replay++ },
                label = { Text(if (available) a.key else a.key + " (no art)") },
            )
        }
    }

    CharacterView(
        packId = pack.id,
        anim = anim,
        speed = speed,
        loop = loop,
        forcedFrame = if (paused) step else null,
        playKey = replay,
        breathing = breathing,
        crossfade = crossfade,
        inBetweens = inBetweens,
        onFrame = { shownFrame = it },
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .padding(vertical = 8.dp),
    )
    Text(stringResource(R.string.debug_frame, shownFrame, anim.frames, speed), color = muted, fontSize = 13.sp)

    Text(stringResource(R.string.debug_speed), color = Color(palette.text), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
    Slider(value = speed, onValueChange = { speed = (it * 4).toInt() / 4f }, valueRange = 0.25f..3f)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.debug_loop), color = Color(palette.text), modifier = Modifier.weight(1f))
        Switch(checked = loop, onCheckedChange = { loop = it; replay++ })
    }
    DebugSwitch(stringResource(R.string.debug_breathing), breathing) { breathing = it }
    DebugSwitch(stringResource(R.string.debug_crossfade), crossfade) { crossfade = it }
    DebugSwitch(stringResource(R.string.debug_inbetweens), inBetweens) { inBetweens = it; replay++ }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.debug_step), color = Color(palette.text), modifier = Modifier.weight(1f))
        Switch(checked = paused, onCheckedChange = { paused = it; if (it) step = shownFrame else replay++ })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { replay++ }, enabled = !paused) { Text(stringResource(R.string.debug_replay)) }
        TextButton(onClick = { step = if (step <= 1) anim.frames else step - 1 }, enabled = paused) { Text(stringResource(R.string.debug_prev)) }
        TextButton(onClick = { step = if (step >= anim.frames) 1 else step + 1 }, enabled = paused) { Text(stringResource(R.string.debug_next)) }
    }
}

@Composable
private fun DebugSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalAppPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, color = Color(palette.text), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
