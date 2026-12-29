package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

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
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `cities are in alphabetical order, whatever the case and the accents`() {
        val cities = listOf("Paris", "Évry", "lyon", "Zurich", "Dijon", "Amiens").map { City(it, 0.0) }
        assertEquals(
            listOf("Amiens", "Dijon", "Évry", "lyon", "Paris", "Zurich"),
            cities.inAlphabeticalOrder().map { it.name },
        )
    }

    @Test
    fun `an unknown temperature is shown as an en dash`() {
        assertEquals("\u2013", City("Brest", null).temperatureText)
    }
}
