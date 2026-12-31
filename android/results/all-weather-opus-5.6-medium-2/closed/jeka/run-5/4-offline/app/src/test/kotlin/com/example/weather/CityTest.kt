package com.example.weather

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun label(temperature: Double) = City("Paris", temperature).temperatureLabel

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
    fun `temperature just below zero has no sign`() {
        assertEquals("0 °C", label(-0.4))
    }

    @Test
    fun `cities are sorted ignoring case and accents`() {
        val names = listOf("Zurich", "Évry", "oslo", "Paris", "Berlin", "Florence", "Dublin")
        assertEquals(
            listOf("Berlin", "Dublin", "Évry", "Florence", "oslo", "Paris", "Zurich"),
            names.map { City(it, 0.0) }.alphabetical(Locale.ENGLISH).map { it.name },
        )
    }

    @Test
    fun `an unknown temperature is shown as an en dash`() {
        assertEquals("\u2013", City("Paris", null).temperatureLabel)
    }
}
