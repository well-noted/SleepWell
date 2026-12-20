package com.wellnoted.sleeptimer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellnoted.sleeptimer.R
import com.wellnoted.sleeptimer.data.Settings
import com.wellnoted.sleeptimer.data.TimerStore
import com.wellnoted.sleeptimer.theme.AppPalette
import com.wellnoted.sleeptimer.theme.AppPalettes
import com.wellnoted.sleeptimer.theme.ColorMath
import com.wellnoted.sleeptimer.theme.PalettePreset
import com.wellnoted.sleeptimer.theme.PaletteSlot

@Composable
private fun slotLabel(slot: PaletteSlot): String = stringResource(
    when (slot) {
        PaletteSlot.BACKGROUND -> R.string.color_background
        PaletteSlot.TEXT -> R.string.color_text
        PaletteSlot.ACCENT -> R.string.color_accent
        PaletteSlot.DIAL_START -> R.string.color_dial_start
        PaletteSlot.DIAL_END -> R.string.color_dial_end
        PaletteSlot.DIAL_TRACK -> R.string.color_dial_track
        PaletteSlot.KNOB -> R.string.color_knob
        PaletteSlot.BUTTON -> R.string.color_button
    },
)

/** Theme presets, plus an advanced section where every colour can be set from a wheel. */
@Composable
fun AppearanceSection(store: TimerStore, settings: Settings) {
    val palette = LocalAppPalette.current
    var customizing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val active = settings.palette

    Text(
        stringResource(R.string.appearance_title),
        color = MaterialColor.accent(),
        fontSize = 14.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
    )

    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(AppPalettes.presets, key = { it.id }) { preset ->
            PresetCard(preset, selected = settings.paletteId == preset.id) {
                store.updateSettings { it.copy(paletteId = preset.id) }
            }
        }
    }

    TextButton(onClick = { customizing = !customizing }, modifier = Modifier.padding(top = 4.dp)) {
        Text(stringResource(if (customizing) R.string.hide_custom_colors else R.string.custom_colors))
    }

    if (customizing) {
        Text(
            stringResource(R.string.custom_colors_hint),
            color = Color(palette.mutedText),
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        val weak = active.lowContrastSlots().toSet()
        PaletteSlot.entries.forEach { slot ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editing = slot.key }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Swatch(active[slot], Modifier.size(32.dp))
                Column(Modifier.weight(1f)) {
                    Text(slotLabel(slot), color = Color(palette.text), fontSize = 16.sp)
                    Text(
                        if (slot in weak) stringResource(R.string.low_contrast) else ColorMath.toHex(active[slot]),
                        color = if (slot in weak) WarningColor else Color(palette.mutedText),
                        fontSize = 13.sp,
                    )
                }
            }
        }
        TextButton(onClick = { store.updateSettings { it.copy(paletteId = AppPalettes.default.id) } }) {
            Text(stringResource(R.string.reset_colors))
        }
    }

    editing?.let { key ->
        val slot = PaletteSlot.entries.first { it.key == key }
        ColorPickerDialog(
            title = slotLabel(slot),
            initial = active[slot],
            confirmText = stringResource(R.string.ok),
            dismissText = stringResource(R.string.cancel),
            onPick = { color ->
                // Editing starts from whatever is showing now, so tweaking a preset keeps the rest of it.
                store.updateSettings {
                    it.copy(paletteId = AppPalettes.CUSTOM_ID, customPalette = active.with(slot, color))
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun PresetCard(preset: PalettePreset, selected: Boolean, onClick: () -> Unit) {
    val p = preset.palette
    val border = if (selected) BorderStroke(2.dp, Color(p.accent)) else BorderStroke(1.dp, Color(p.divider))
    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(p.background))
            .border(border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = preset.name }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // A tiny dial: track, gradient end caps and knob.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Swatch(p.dialStart, Modifier.size(16.dp))
            Swatch(p.dialEnd, Modifier.size(16.dp))
            Swatch(p.knob, Modifier.size(10.dp))
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(p.dialTrack)))
        Text(preset.name, color = Color(p.text), fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun Swatch(argb: Int, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(Color(argb)).border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape))
}

private object MaterialColor {
    @Composable
    fun accent(): Color = androidx.compose.material3.MaterialTheme.colorScheme.primary
}
