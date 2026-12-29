package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun textOf(temperature: Double) = City("Paris", temperature, "rain").temperatureText()

    private fun sorted(vararg names: String) =
        names.map { City(it, 0.0) }.inAlphabeticalOrder().map { it.name }

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", textOf(12.4))
        assertEquals("13 °C", textOf(12.5))
        assertEquals("13 °C", textOf(12.6))
        assertEquals("20 °C", textOf(20.0))
    }

    @Test
    fun `negative temperature is rounded to the nearest integer`() {
        assertEquals("-3 °C", textOf(-3.4))
        assertEquals("-4 °C", textOf(-3.6))
    }

    @Test
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", textOf(-0.4))
    }

    @Test
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", City("Paris", null, "rain").temperatureText())
    }

    @Test
    fun `cities are in alphabetical order`() {
        assertEquals(listOf("Berlin", "Madrid", "Paris"), sorted("Paris", "Berlin", "Madrid"))
    }

    @Test
    fun `alphabetical order ignores case and accents`() {
        assertEquals(
            listOf("amsterdam", "Évreux", "Lyon", "Zurich"),
            sorted("Zurich", "Évreux", "amsterdam", "Lyon")
        )
    }
}
