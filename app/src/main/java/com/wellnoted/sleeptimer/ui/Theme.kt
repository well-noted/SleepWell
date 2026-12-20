package com.wellnoted.sleeptimer.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import com.wellnoted.sleeptimer.theme.AppPalette
import com.wellnoted.sleeptimer.theme.AppPalettes
import com.wellnoted.sleeptimer.theme.ColorMath

val WarningColor = Color(0xFFFFB74D)
val GoodColor = Color(0xFF81C995)

/** The colours the user chose; read it wherever a screen needs one. */
val LocalAppPalette = staticCompositionLocalOf { AppPalettes.default.palette }

/** The system's condensed sans-serif, close to the tall digits of the original app. */
val CondensedFamily = FontFamily(
    Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)),
)

fun colorSchemeFor(p: AppPalette): ColorScheme {
    val base = if (ColorMath.isDark(p.background)) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = Color(p.accent),
        onPrimary = Color(p.onAccent),
        secondary = Color(p.dialStart),
        background = Color(p.background),
        onBackground = Color(p.text),
        surface = Color(p.background),
        onSurface = Color(p.text),
        onSurfaceVariant = Color(p.mutedText),
        surfaceContainerHigh = Color(ColorMath.blend(p.background, p.text, 0.1f)),
        outline = Color(p.mutedText),
        outlineVariant = Color(p.divider),
    )
}

@Composable
fun SleepWellTheme(palette: AppPalette = AppPalettes.default.palette, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(colorScheme = colorSchemeFor(palette), content = content)
    }
}
