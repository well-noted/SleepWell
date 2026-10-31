package com.wellnoted.sleeptimer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface

val DialBlue = Color(0xFF8FB8FF)
val DialViolet = Color(0xFF6C63E8)
val DialTrack = Color(0xFF3A3A3A)
val Knob = Color(0xFFEDEDED)
val WarningColor = Color(0xFFFFB74D)

/** The system's condensed sans-serif, close to the tall digits of the original app. */
val CondensedFamily = FontFamily(
    Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)),
)

private val colors = darkColorScheme(
    primary = Color(0xFF9FA8FF),
    onPrimary = Color.Black,
    secondary = DialBlue,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceContainerHigh = Color(0xFF1C1C1E),
)

@Composable
fun SleepWellTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
