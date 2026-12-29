package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaidEditionTest {

    @Test
    fun `has its own application id`() {
        assertEquals("com.example.weather.paid", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `shows all the cities`() {
        assertNull(BuildConfig.CITY_LIMIT)
    }
}
