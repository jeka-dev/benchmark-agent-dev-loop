package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionTest {

    private fun cities(count: Int) = List(count) { City("City $it", 0.0) }

    @Test
    fun `free edition shows the first three cities only`() {
        assertEquals(cities(3), Edition.FREE.shown(cities(5)))
        assertEquals(cities(2), Edition.FREE.shown(cities(2)))
    }

    @Test
    fun `free edition leaves cities out from the fourth one`() {
        assertFalse(Edition.FREE.leavesOut(cities(0)))
        assertFalse(Edition.FREE.leavesOut(cities(3)))
        assertTrue(Edition.FREE.leavesOut(cities(4)))
    }

    @Test
    fun `paid edition shows all the cities`() {
        assertEquals(cities(50), Edition.PAID.shown(cities(50)))
        assertFalse(Edition.PAID.leavesOut(cities(50)))
    }

    /** Run for each flavor, it checks that the build gives each application its own edition. */
    @Test
    fun `application id matches the edition`() {
        val expected = when (Edition.current) {
            Edition.FREE -> "com.example.weather.free"
            Edition.PAID -> "com.example.weather.paid"
        }
        assertEquals(expected, BuildConfig.APPLICATION_ID)
    }
}
