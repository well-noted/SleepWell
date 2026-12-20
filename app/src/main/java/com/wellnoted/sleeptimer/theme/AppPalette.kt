package com.wellnoted.sleeptimer.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** The parts of the app a user can recolour. */
enum class PaletteSlot(val key: String) {
    BACKGROUND("background"),
    TEXT("text"),
    ACCENT("accent"),
    DIAL_START("dial_start"),
    DIAL_END("dial_end"),
    DIAL_TRACK("dial_track"),
    KNOB("knob"),
    BUTTON("button"),
}

/**
 * The app's colours as plain ARGB ints, so they can be stored, compared and unit-tested without
 * Compose. Everything else (muted text, dividers, text on the main button) is derived.
 */
data class AppPalette(
    val background: Int,
    val text: Int,
    val accent: Int,
    val dialStart: Int,
    val dialEnd: Int,
    val dialTrack: Int,
    val knob: Int,
    val button: Int,
) {
    operator fun get(slot: PaletteSlot): Int = when (slot) {
        PaletteSlot.BACKGROUND -> background
        PaletteSlot.TEXT -> text
        PaletteSlot.ACCENT -> accent
        PaletteSlot.DIAL_START -> dialStart
        PaletteSlot.DIAL_END -> dialEnd
        PaletteSlot.DIAL_TRACK -> dialTrack
        PaletteSlot.KNOB -> knob
        PaletteSlot.BUTTON -> button
    }

    fun with(slot: PaletteSlot, color: Int): AppPalette {
        val c = color or OPAQUE
        return when (slot) {
            PaletteSlot.BACKGROUND -> copy(background = c)
            PaletteSlot.TEXT -> copy(text = c)
            PaletteSlot.ACCENT -> copy(accent = c)
            PaletteSlot.DIAL_START -> copy(dialStart = c)
            PaletteSlot.DIAL_END -> copy(dialEnd = c)
            PaletteSlot.DIAL_TRACK -> copy(dialTrack = c)
            PaletteSlot.KNOB -> copy(knob = c)
            PaletteSlot.BUTTON -> copy(button = c)
        }
    }

    /** Secondary text: the text colour blended 30% towards the background. */
    val mutedText: Int get() = ColorMath.blend(text, background, 0.3f)

    val divider: Int get() = ColorMath.blend(text, background, 0.85f)

    /** Black or white, whichever is easier to read on the main button. */
    val onButton: Int get() = ColorMath.readableOn(button)

    val onAccent: Int get() = ColorMath.readableOn(accent)

    /** Slots whose contrast against the background is too low to read comfortably. */
    fun lowContrastSlots(): List<PaletteSlot> = buildList {
        if (ColorMath.contrast(text, background) < MIN_TEXT_CONTRAST) add(PaletteSlot.TEXT)
        if (ColorMath.contrast(accent, background) < MIN_GRAPHIC_CONTRAST) add(PaletteSlot.ACCENT)
        if (ColorMath.contrast(button, background) < MIN_GRAPHIC_CONTRAST) add(PaletteSlot.BUTTON)
        if (ColorMath.contrast(dialStart, background) < MIN_GRAPHIC_CONTRAST) add(PaletteSlot.DIAL_START)
        if (ColorMath.contrast(dialEnd, background) < MIN_GRAPHIC_CONTRAST) add(PaletteSlot.DIAL_END)
        if (ColorMath.contrast(knob, background) < MIN_GRAPHIC_CONTRAST) add(PaletteSlot.KNOB)
    }

    /** Compact storage form: eight 8-digit hex values in slot order, comma separated. */
    fun encode(): String = PaletteSlot.entries.joinToString(",") { "%08X".format(this[it]) }

    companion object {
        const val OPAQUE = 0xFF000000.toInt()

        /** WCAG AA for normal text, and for large text or graphics. */
        const val MIN_TEXT_CONTRAST = 4.5
        const val MIN_GRAPHIC_CONTRAST = 3.0

        /** Parses [encode]'s output; null for anything malformed so a bad value can't brick the UI. */
        fun decode(s: String?): AppPalette? {
            val parts = s?.split(",") ?: return null
            if (parts.size != PaletteSlot.entries.size) return null
            val v = parts.map { it.trim().toLongOrNull(16)?.toInt() ?: return null }
            return AppPalette(v[0] or OPAQUE, v[1] or OPAQUE, v[2] or OPAQUE, v[3] or OPAQUE, v[4] or OPAQUE, v[5] or OPAQUE, v[6] or OPAQUE, v[7] or OPAQUE)
        }
    }
}

data class PalettePreset(val id: String, val name: String, val palette: AppPalette)

/** Calm, low-glare presets for use in a dark bedroom. The first is the original look. */
object AppPalettes {
    const val CUSTOM_ID = "custom"

    private fun p(bg: Long, text: Long, accent: Long, start: Long, end: Long, track: Long, knob: Long, button: Long) =
        AppPalette(bg.toInt(), text.toInt(), accent.toInt(), start.toInt(), end.toInt(), track.toInt(), knob.toInt(), button.toInt())

    val presets: List<PalettePreset> = listOf(
        PalettePreset("midnight", "Midnight", p(0xFF000000, 0xFFFFFFFF, 0xFF9FA8FF, 0xFF8FB8FF, 0xFF6C63E8, 0xFF3A3A3A, 0xFFEDEDED, 0xFFFFFFFF)),
        PalettePreset("twilight", "Twilight", p(0xFF0F1230, 0xFFE8EAFF, 0xFFA9B4FF, 0xFF7FA7FF, 0xFF8B6CE8, 0xFF2A2E5A, 0xFFF0F0FF, 0xFFC9CEFF)),
        PalettePreset("lavender", "Lavender Dusk", p(0xFF1A1426, 0xFFF1E9FF, 0xFFC3A6FF, 0xFFD6A7F5, 0xFF8E7CF0, 0xFF3A2F52, 0xFFF5EEFF, 0xFFD9C8FF)),
        PalettePreset("ocean", "Deep Ocean", p(0xFF06161F, 0xFFE3F4F8, 0xFF7FD1DE, 0xFF6FD6D0, 0xFF4C86D9, 0xFF1F3A47, 0xFFE8F8FA, 0xFFA9E3E8)),
        PalettePreset("forest", "Forest Night", p(0xFF0B1712, 0xFFE6F2E8, 0xFF9BD3A7, 0xFFA8DDA0, 0xFF4FA38A, 0xFF223A2E, 0xFFEAF5EC, 0xFFB7E2BE)),
        PalettePreset("ember", "Ember Glow", p(0xFF1A0F0A, 0xFFFFE9D6, 0xFFF2B27A, 0xFFFFC38A, 0xFFE0795A, 0xFF3F2A20, 0xFFFFEBDD, 0xFFF5C9A3)),
        PalettePreset("moonstone", "Moonstone", p(0xFF12151A, 0xFFE6E9EE, 0xFFAEB9CC, 0xFFB8C7DD, 0xFF7F90B0, 0xFF2B313B, 0xFFEEF1F5, 0xFFCBD3E1)),
        PalettePreset("rose", "Rose Quartz", p(0xFF1D1017, 0xFFFFE8F0, 0xFFF0A6C0, 0xFFF7B6CF, 0xFFB67CE0, 0xFF3B2431, 0xFFFFEEF4, 0xFFF3C3D6)),
    )

    val default: PalettePreset get() = presets.first()

    fun byId(id: String): PalettePreset? = presets.firstOrNull { it.id == id }
}

/** Colour arithmetic on ARGB ints, written without Android classes so it runs in plain unit tests. */
object ColorMath {
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun rgb(r: Int, g: Int, b: Int): Int = AppPalette.OPAQUE or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /** [from] moved [amount] (0..1) of the way towards [to]. */
    fun blend(from: Int, to: Int, amount: Float): Int = rgb(
        (red(from) + (red(to) - red(from)) * amount).roundToInt(),
        (green(from) + (green(to) - green(from)) * amount).roundToInt(),
        (blue(from) + (blue(to) - blue(from)) * amount).roundToInt(),
    )

    private fun channel(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    /** WCAG relative luminance, 0 (black) to 1 (white). */
    fun luminance(c: Int): Double = 0.2126 * channel(red(c)) + 0.7152 * channel(green(c)) + 0.0722 * channel(blue(c))

    /** WCAG contrast ratio, 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    fun readableOn(background: Int): Int {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        return if (contrast(black, background) >= contrast(white, background)) black else white
    }

    fun isDark(c: Int): Boolean = luminance(c) < 0.18

    /** Hue 0..360, saturation 0..1, value 0..1. */
    data class Hsv(val h: Float, val s: Float, val v: Float)

    fun toHsv(c: Int): Hsv {
        val r = red(c) / 255f
        val g = green(c) / 255f
        val b = blue(c) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        val h = when {
            d == 0f -> 0f
            mx == r -> 60f * (((g - b) / d) % 6f)
            mx == g -> 60f * (((b - r) / d) + 2f)
            else -> 60f * (((r - g) / d) + 4f)
        }
        return Hsv(if (h < 0) h + 360f else h, if (mx == 0f) 0f else d / mx, mx)
    }

    fun fromHsv(h: Float, s: Float, v: Float): Int {
        val hh = ((h % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f)
        val vv = v.coerceIn(0f, 1f)
        val c = vv * ss
        val x = c * (1 - abs((hh / 60f) % 2f - 1f))
        val m = vv - c
        val (r, g, b) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return rgb(((r + m) * 255f).roundToInt(), ((g + m) * 255f).roundToInt(), ((b + m) * 255f).roundToInt())
    }

    fun toHex(c: Int): String = "#%06X".format(c and 0xFFFFFF)
}
