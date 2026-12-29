package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class PaidBuildTest {

    @Test
    fun `this build is the paid edition`() {
        assertEquals(Edition.PAID, BuildConfig.EDITION)
        assertEquals("com.example.weather.paid", BuildConfig.APPLICATION_ID)
    }
}
