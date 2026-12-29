package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks the edition being built: run with each flavor. */
class EditionTest {

    @Test
    fun `the flavor gives the edition and the application id`() {
        val (edition, id) = when (BuildConfig.FLAVOR) {
            "free" -> Edition.FREE to "com.example.weather.free"
            "paid" -> Edition.PAID to "com.example.weather.paid"
            else -> error("Unknown flavor ${BuildConfig.FLAVOR}")
        }
        assertEquals(edition, Edition.current)
        assertEquals(id, BuildConfig.APPLICATION_ID)
    }
}
