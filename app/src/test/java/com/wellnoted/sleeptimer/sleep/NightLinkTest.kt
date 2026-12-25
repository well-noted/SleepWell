package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightLinkTest {
    @Test
    fun linkRoundTripsTheSessionId() {
        val id = 1_774_220_400_000L
        assertEquals("sleepwell://night/1774220400000", NightLink.uriFor(id))
        assertEquals(id, NightLink.idFrom(NightLink.uriFor(id)))
    }

    @Test
    fun trailingSlashIsAccepted() {
        assertEquals(42L, NightLink.idFrom("sleepwell://night/42/"))
    }

    @Test
    fun anythingElseIsRejected() {
        listOf(
            null,
            "",
            "sleepwell://night",
            "sleepwell://night/",
            "sleepwell://night/abc",
            "sleepwell://night/-5",
            "sleepwell://night/12?x=1",
            "sleepwell://night/12/34",
            "sleepwell://stats/12",
            "https://night/12",
            "sleepwell://night/1234567890123456789",
        ).forEach { assertNull(it, NightLink.idFrom(it)) }
    }
}
