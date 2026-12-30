package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

/** The settings of the edition under test: `jeka android: buildVariants` runs the tests on each one. */
class EditionTest {

    @Test
    fun `each edition has its application id and its number of cities`() {
        val expected = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to 3
            "paid" -> "com.example.weather.paid" to Int.MAX_VALUE
            else -> error("Unknown edition: ${BuildConfig.FLAVOR}")
        }
        assertEquals(expected, BuildConfig.APPLICATION_ID to BuildConfig.MAX_CITIES)
    }
}
