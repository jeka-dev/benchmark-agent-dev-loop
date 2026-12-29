package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionTest {

    @Test
    fun `is the paid edition`() {
        assertEquals("com.example.weather.paid", BuildConfig.APPLICATION_ID)
        assertTrue(BuildConfig.PAID)
    }
}
