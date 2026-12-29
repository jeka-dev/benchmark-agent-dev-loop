package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionTest {

    private fun cities(count: Int) = List(count) { City("City $it", 10.0) }

    @Test
    fun `free shows the first three cities, and hides the others`() {
        assertEquals(cities(3), Edition.FREE.visible(cities(4)))
        assertTrue(Edition.FREE.hidesSome(cities(4)))
    }

    @Test
    fun `free hides nothing up to three cities`() {
        for (count in 0..3) {
            assertEquals(cities(count), Edition.FREE.visible(cities(count)))
            assertFalse(Edition.FREE.hidesSome(cities(count)))
        }
    }

    @Test
    fun `paid never hides a city`() {
        for (count in listOf(0, 3, 4, 50)) {
            assertEquals(cities(count), Edition.PAID.visible(cities(count)))
            assertFalse(Edition.PAID.hidesSome(cities(count)))
        }
    }
}
