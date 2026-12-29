package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrentEditionTest {

    @Test
    fun `the free flavor builds the free edition`() {
        assertEquals(Edition.FREE, CURRENT_EDITION)
    }
}
