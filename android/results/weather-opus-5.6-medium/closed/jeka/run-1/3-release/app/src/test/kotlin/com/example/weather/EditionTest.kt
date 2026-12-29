package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionTest {

    private fun cities(count: Int) = (1..count).map { City("City $it", 0.0) }

    @Test
    fun freeShowsTheFirstThreeCities() {
        assertEquals(cities(3), Edition.FREE.shown(cities(5)))
        assertEquals(cities(3), Edition.FREE.shown(cities(3)))
        assertEquals(cities(2), Edition.FREE.shown(cities(2)))
    }

    @Test
    fun freeHidesSomeOnlyBeyondThreeCities() {
        assertFalse(Edition.FREE.hidesSome(cities(0)))
        assertFalse(Edition.FREE.hidesSome(cities(3)))
        assertTrue(Edition.FREE.hidesSome(cities(4)))
    }

    @Test
    fun paidShowsAllTheCities() {
        assertEquals(cities(100), Edition.PAID.shown(cities(100)))
        assertFalse(Edition.PAID.hidesSome(cities(100)))
    }

    @Test
    fun theBuiltEditionMatchesItsApplicationId() {
        val expected = when (BuildConfig.APPLICATION_ID) {
            "com.example.weather.free" -> Edition.FREE
            "com.example.weather.paid" -> Edition.PAID
            else -> throw AssertionError("Unexpected application id ${BuildConfig.APPLICATION_ID}")
        }
        assertEquals(expected, Edition.current)
    }
}
