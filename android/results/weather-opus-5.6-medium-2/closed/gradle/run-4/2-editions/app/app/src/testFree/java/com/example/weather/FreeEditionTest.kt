package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class FreeEditionTest {

    @Test
    fun `has its own application id`() {
        assertEquals("com.example.weather.free", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `shows three cities`() {
        assertEquals(3, BuildConfig.CITY_LIMIT)
    }
}
