package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun textOf(temperature: Double?) = City("Paris", temperature).temperatureText

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", textOf(12.4))
        assertEquals("13 °C", textOf(12.5))
        assertEquals("13 °C", textOf(12.6))
        assertEquals("12 °C", textOf(12.0))
    }

    @Test
    fun `temperature below zero is rounded to the nearest integer`() {
        assertEquals("-3 °C", textOf(-3.4))
        assertEquals("-4 °C", textOf(-3.6))
    }

    @Test
    fun `an unknown temperature is an en dash`() {
        assertEquals("\u2013", textOf(null))
    }

    @Test
    fun `zero has no sign`() {
        assertEquals("0 °C", textOf(-0.4))
    }

    @Test
    fun `cities are in alphabetical order, whatever case and accents`() {
        val names = listOf("Zurich", "Évreux", "oslo", "Paris", "Amsterdam", "Exeter")
        assertEquals(
            listOf("Amsterdam", "Évreux", "Exeter", "oslo", "Paris", "Zurich"),
            names.map { City(it, 0.0) }.inAlphabeticalOrder().map { it.name }
        )
    }
}
