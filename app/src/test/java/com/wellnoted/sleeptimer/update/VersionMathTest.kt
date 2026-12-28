package com.wellnoted.sleeptimer.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionMathTest {
    @Test
    fun comparesNumberByNumber() {
        assertTrue(VersionMath.isNewer("v1.2", "1.1"))
        assertTrue(VersionMath.isNewer("v1.10", "1.9"))
        assertTrue(VersionMath.isNewer("v1.1.1", "1.1"))
        assertFalse(VersionMath.isNewer("v1.1", "1.1"))
        assertFalse(VersionMath.isNewer("v1.1.0", "1.1"))
        assertFalse(VersionMath.isNewer("v1.0", "1.1"))
    }

    @Test
    fun ignoresTagsThatAreNotVersions() {
        assertFalse(VersionMath.isNewer("nightly", "1.1"))
        assertFalse(VersionMath.isNewer("v2.0-beta", "1.1"))
    }

    @Test
    fun checksOnceADay() {
        val day = 24 * 60 * 60_000L
        assertTrue(VersionMath.isDue(0, 10 * day))
        assertFalse(VersionMath.isDue(10 * day, 10 * day + day - 1))
        assertTrue(VersionMath.isDue(10 * day, 11 * day))
        assertTrue(VersionMath.isDue(10 * day, 9 * day))
    }
}
