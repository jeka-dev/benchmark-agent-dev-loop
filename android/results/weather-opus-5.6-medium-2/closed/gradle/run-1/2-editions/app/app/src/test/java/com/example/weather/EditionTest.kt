package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionTest {

    private fun cities(count: Int) = List(count) { City("City $it", 0.0) }

    @Test
    fun `the free edition shows the first three cities`() {
        assertEquals(cities(3), Edition.FREE.shown(cities(4)))
        assertEquals(cities(3), Edition.FREE.shown(cities(3)))
        assertEquals(cities(2), Edition.FREE.shown(cities(2)))
        assertEquals(cities(0), Edition.FREE.shown(cities(0)))
    }

    @Test
    fun `the free edition hides some cities only when there are more than three`() {
        assertTrue(Edition.FREE.hidesSome(cities(4)))
        assertFalse(Edition.FREE.hidesSome(cities(3)))
        assertFalse(Edition.FREE.hidesSome(cities(0)))
    }

    @Test
    fun `the paid edition shows all the cities, and never hides any`() {
        for (count in listOf(0, 3, 4, 100)) {
            assertEquals(cities(count), Edition.PAID.shown(cities(count)))
            assertFalse(Edition.PAID.hidesSome(cities(count)))
        }
    }
}
