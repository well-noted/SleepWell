package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartMathTest {
    @Test
    fun slotIndexFindsTheColumnAndClampsAtTheEdges() {
        // 7 columns, 100 px each, plot starts at x = 30.
        assertEquals(0, ChartMath.slotIndex(30f, 30f, 700f, 7))
        assertEquals(0, ChartMath.slotIndex(129f, 30f, 700f, 7))
        assertEquals(1, ChartMath.slotIndex(131f, 30f, 700f, 7))
        assertEquals(6, ChartMath.slotIndex(729f, 30f, 700f, 7))
        assertEquals(0, ChartMath.slotIndex(-50f, 30f, 700f, 7))
        assertEquals(6, ChartMath.slotIndex(5000f, 30f, 700f, 7))
    }

    @Test
    fun slotIndexSurvivesDegenerateInput() {
        assertEquals(0, ChartMath.slotIndex(10f, 0f, 100f, 0))
        assertEquals(0, ChartMath.slotIndex(10f, 0f, 0f, 5))
    }

    @Test
    fun barHeightIsProportionalAndClamped() {
        assertEquals(50f, ChartMath.barHeight(4f, 8f, 100f), 1e-6f)
        assertEquals(100f, ChartMath.barHeight(20f, 8f, 100f), 1e-6f)
        assertEquals(0f, ChartMath.barHeight(-1f, 8f, 100f), 1e-6f)
        assertEquals(0f, ChartMath.barHeight(5f, 0f, 100f), 1e-6f)
    }

    @Test
    fun labelsThinOutAsBarsGetNarrower() {
        assertEquals(1, ChartMath.labelEvery(7))
        assertEquals(5, ChartMath.labelEvery(30))
        assertEquals(15, ChartMath.labelEvery(90))
    }
}
