package com.wellnoted.sleeptimer.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPaletteTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun defaultPresetIsTheOriginalLook() {
        val p = AppPalettes.default.palette
        assertEquals(black, p.background)
        assertEquals(white, p.button)
        assertEquals(0xFF8FB8FF.toInt(), p.dialStart)
        assertEquals(0xFF6C63E8.toInt(), p.dialEnd)
    }

    @Test
    fun thereAreSixToEightPresetsWithUniqueIds() {
        val n = AppPalettes.presets.size
        assertTrue(n in 6..8)
        assertEquals(n, AppPalettes.presets.map { it.id }.toSet().size)
        assertTrue(AppPalettes.presets.none { it.id == AppPalettes.CUSTOM_ID })
    }

    @Test
    fun everyPresetIsDarkAndReadable() {
        AppPalettes.presets.forEach { preset ->
            assertTrue(preset.name, ColorMath.isDark(preset.palette.background))
            assertTrue("${preset.name} low contrast: ${preset.palette.lowContrastSlots()}", preset.palette.lowContrastSlots().isEmpty())
        }
    }

    @Test
    fun encodeAndDecodeRoundTrip() {
        AppPalettes.presets.forEach { assertEquals(it.palette, AppPalette.decode(it.palette.encode())) }
    }

    @Test
    fun decodeRejectsGarbage() {
        assertNull(AppPalette.decode(null))
        assertNull(AppPalette.decode(""))
        assertNull(AppPalette.decode("1,2,3"))
        assertNull(AppPalette.decode(AppPalettes.default.palette.encode().replace("F", "Z")))
    }

    @Test
    fun withReplacesOnlyThatSlotAndForcesOpaque() {
        val p = AppPalettes.default.palette.with(PaletteSlot.ACCENT, 0x00123456)
        assertEquals(0xFF123456.toInt(), p.accent)
        assertEquals(AppPalettes.default.palette.copy(accent = 0xFF123456.toInt()), p)
        assertEquals(0xFF123456.toInt(), p[PaletteSlot.ACCENT])
    }

    @Test
    fun contrastMatchesWcagReferenceValues() {
        assertEquals(21.0, ColorMath.contrast(black, white), 1e-6)
        assertEquals(1.0, ColorMath.contrast(white, white), 1e-6)
    }

    @Test
    fun lowContrastIsFlagged() {
        val p = AppPalettes.default.palette.with(PaletteSlot.TEXT, 0xFF0A0A0A.toInt())
        assertTrue(PaletteSlot.TEXT in p.lowContrastSlots())
    }

    @Test
    fun readableOnPicksBlackOnLightAndWhiteOnDark() {
        assertEquals(black, ColorMath.readableOn(white))
        assertEquals(white, ColorMath.readableOn(black))
        assertEquals(white, ColorMath.readableOn(0xFF3B2F6E.toInt()))
    }

    @Test
    fun hsvRoundTripsForEveryChannelCombination() {
        for (r in 0..255 step 51) for (g in 0..255 step 51) for (b in 0..255 step 51) {
            val c = ColorMath.rgb(r, g, b)
            val h = ColorMath.toHsv(c)
            assertEquals(c, ColorMath.fromHsv(h.h, h.s, h.v))
        }
    }

    @Test
    fun hsvKnownColours() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.fromHsv(0f, 1f, 1f))
        assertEquals(0xFF00FF00.toInt(), ColorMath.fromHsv(120f, 1f, 1f))
        assertEquals(0xFF0000FF.toInt(), ColorMath.fromHsv(240f, 1f, 1f))
        assertEquals(white, ColorMath.fromHsv(77f, 0f, 1f))
        assertEquals(black, ColorMath.fromHsv(77f, 1f, 0f))
        assertEquals(120f, ColorMath.toHsv(0xFF00FF00.toInt()).h, 0.01f)
    }

    @Test
    fun hueWrapsAround() {
        assertEquals(ColorMath.fromHsv(10f, 1f, 1f), ColorMath.fromHsv(370f, 1f, 1f))
        assertEquals(ColorMath.fromHsv(350f, 1f, 1f), ColorMath.fromHsv(-10f, 1f, 1f))
    }

    @Test
    fun blendAndHex() {
        assertEquals(0xFF808080.toInt(), ColorMath.blend(black, white, 0.5f))
        assertEquals("#6C63E8", ColorMath.toHex(0xFF6C63E8.toInt()))
    }

    @Test
    fun mutedTextSitsBetweenTextAndBackground() {
        val p = AppPalettes.default.palette
        assertTrue(ColorMath.contrast(p.mutedText, p.background) < ColorMath.contrast(p.text, p.background))
        assertTrue(ColorMath.contrast(p.mutedText, p.background) >= AppPalette.MIN_TEXT_CONTRAST)
    }
}
