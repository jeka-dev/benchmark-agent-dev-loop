package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun label(temperature: Double?) = City("Paris", temperature).temperatureLabel

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", label(12.4))
        assertEquals("13 °C", label(12.5))
        assertEquals("13 °C", label(12.6))
        assertEquals("20 °C", label(20.0))
    }

    @Test
    fun `negative temperature is rounded to the nearest integer`() {
        assertEquals("-3 °C", label(-3.4))
        assertEquals("-4 °C", label(-3.6))
    }

    @Test
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", label(-0.4))
    }

    @Test
    fun `an unknown temperature is an en dash`() {
        assertEquals("\u2013", label(null))
    }

    @Test
    fun `cities are in alphabetical order, whatever the case and the accents`() {
        val names = listOf("Zurich", "Évreux", "paris", "Oslo", "Florence", "Amsterdam")
        assertEquals(
            listOf("Amsterdam", "Évreux", "Florence", "Oslo", "paris", "Zurich"),
            names.map { City(it, 1.0) }.sortedByName().map { it.name },
        )
    }
}
