package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionTest {

    private fun cities(count: Int) = List(count) { City("City $it", 0.0) }

    @Test
    fun `free edition shows the first three cities`() {
        assertEquals(cities(3), Edition.FREE.shown(cities(5)))
        assertEquals(cities(3), Edition.FREE.shown(cities(3)))
        assertEquals(cities(2), Edition.FREE.shown(cities(2)))
    }

    @Test
    fun `free edition hides some from four cities on`() {
        assertFalse(Edition.FREE.hidesSome(cities(0)))
        assertFalse(Edition.FREE.hidesSome(cities(3)))
        assertTrue(Edition.FREE.hidesSome(cities(4)))
    }

    @Test
    fun `paid edition shows all the cities and hides none`() {
        assertEquals(cities(50), Edition.PAID.shown(cities(50)))
        assertFalse(Edition.PAID.hidesSome(cities(50)))
    }
}
