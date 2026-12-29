package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrentEditionTest {

    @Test
    fun `the paid flavor builds the paid edition`() {
        assertEquals(Edition.PAID, CURRENT_EDITION)
    }
}
