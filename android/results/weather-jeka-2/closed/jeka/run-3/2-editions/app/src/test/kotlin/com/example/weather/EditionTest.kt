package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** What differs between the editions. Runs with each of them, in 'jeka android: buildVariants'. */
@RunWith(RobolectricTestRunner::class)
class EditionTest {

    @Test
    fun `edition has its application id and its limit`() {
        val app = RuntimeEnvironment.getApplication() as WeatherApplication
        val (id, maxCities) = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to 3
            "paid" -> "com.example.weather.paid" to Int.MAX_VALUE
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(id, BuildConfig.APPLICATION_ID)
        assertEquals(id, app.packageName)
        assertEquals(maxCities, app.maxCities)
    }
}
