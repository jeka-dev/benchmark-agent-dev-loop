package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText()

    @Test
    fun `the temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("20 °C", text(20.0))
    }

    @Test
    fun `a temperature below zero is rounded to the nearest integer`() {
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun `a temperature just below zero has no minus sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `an unknown temperature is an en dash`() {
        assertEquals("\u2013", text(null))
    }

    @Test
    fun `cities are in alphabetical order, whatever the case and the accents`() {
        val cities = listOf("Zurich", "Évreux", "oslo", "Paris", "Amsterdam", "Exeter")
            .map { City(it, 0.0) }

        assertEquals(
            listOf("Amsterdam", "Évreux", "Exeter", "oslo", "Paris", "Zurich"),
            cities.alphabetical().map { it.name },
        )
    }
}
