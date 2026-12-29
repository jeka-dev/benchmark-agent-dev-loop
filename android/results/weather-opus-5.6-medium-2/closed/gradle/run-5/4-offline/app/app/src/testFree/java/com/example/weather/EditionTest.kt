package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EditionTest {

    @Test
    fun `is the free edition`() {
        assertEquals("com.example.weather.free", BuildConfig.APPLICATION_ID)
        assertFalse(BuildConfig.PAID)
    }
}
