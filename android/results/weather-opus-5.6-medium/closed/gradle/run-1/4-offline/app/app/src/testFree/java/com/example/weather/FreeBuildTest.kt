package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class FreeBuildTest {

    @Test
    fun `this build is the free edition`() {
        assertEquals(Edition.FREE, BuildConfig.EDITION)
        assertEquals("com.example.weather.free", BuildConfig.APPLICATION_ID)
    }
}
