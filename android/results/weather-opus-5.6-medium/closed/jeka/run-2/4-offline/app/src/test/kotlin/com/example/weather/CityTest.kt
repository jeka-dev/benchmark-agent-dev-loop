package com.example.weather

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.Locale

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun useAFixedLocale() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    @Test
    fun `temperature is rounded to the nearest integer`() {
        val expected = mapOf(12.4 to 12, 12.5 to 13, 12.6 to 13, 0.0 to 0, -0.4 to 0, -3.4 to -3, -3.6 to -4)
        expected.forEach { (temperature, rounded) ->
            assertEquals("$temperature", rounded, City("Paris", temperature).roundedTemperature)
        }
    }

    @Test
    fun `an unknown temperature stays unknown`() {
        assertNull(City("Paris", null).roundedTemperature)
    }

    @Test
    fun `cities are sorted by name`() {
        assertEquals(listOf("Berlin", "Oslo", "Paris"), sorted("Paris", "Berlin", "Oslo"))
    }

    @Test
    fun `case and accents do not change the order`() {
        assertEquals(listOf("amiens", "Évry", "Lyon", "Zurich"), sorted("Zurich", "Évry", "Lyon", "amiens"))
    }

    private fun sorted(vararg names: String) = names.map { City(it, 0.0) }.inAlphabeticalOrder().map { it.name }
}
