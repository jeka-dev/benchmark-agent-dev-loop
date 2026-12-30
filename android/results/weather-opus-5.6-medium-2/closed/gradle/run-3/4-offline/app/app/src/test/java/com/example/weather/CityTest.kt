package com.example.weather

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setLocale() = Locale.setDefault(Locale.FRANCE)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    private fun text(temperature: Double) = City("Paris", temperature).temperatureText

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("12 °C", text(12.0))
    }

    @Test
    fun `temperature below zero is rounded to the nearest integer`() {
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `an unknown temperature is shown as an en dash`() {
        assertEquals("\u2013", City("Paris", null).temperatureText)
    }

    @Test
    fun `cities are sorted by name, whatever the case and the accents`() {
        val cities = listOf("Paris", "Évry", "lyon", "Zurich", "Dijon", "Amiens").map { City(it, 1.0) }

        assertEquals(
            listOf("Amiens", "Dijon", "Évry", "lyon", "Paris", "Zurich"),
            cities.sortedByName().map { it.name },
        )
    }
}
