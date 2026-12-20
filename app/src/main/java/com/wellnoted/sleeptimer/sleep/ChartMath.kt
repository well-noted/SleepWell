package com.wellnoted.sleeptimer.sleep

/** Geometry shared by the interactive charts, kept free of Compose so it can be unit-tested. */
object ChartMath {
    /** Which of [count] equal-width columns starting at [left] and [plotWidth] wide contains [x] (clamped to the ends). */
    fun slotIndex(x: Float, left: Float, plotWidth: Float, count: Int): Int {
        if (count <= 0 || plotWidth <= 0f) return 0
        return ((x - left) / (plotWidth / count)).toInt().coerceIn(0, count - 1)
    }

    /** Height of a bar for [value] on a 0..[axisMax] axis in a plot [plotHeight] tall. */
    fun barHeight(value: Float, axisMax: Float, plotHeight: Float): Float =
        if (axisMax <= 0f) 0f else (plotHeight * value / axisMax).coerceIn(0f, plotHeight)

    /** How many columns to skip between x-axis labels so about [target] labels fit. */
    fun labelEvery(count: Int, target: Int = 6): Int = if (count <= 7) 1 else Math.ceil(count / target.toDouble()).toInt()
}
