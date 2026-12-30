package com.example.weather

import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText

    @Test
    fun `the temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("12 °C", text(12.0))
    }

    @Test
    fun `a temperature below zero is rounded to the nearest integer`() {
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun `zero has no sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `a temperature that is not known is an en dash`() {
        assertEquals("\u2013", text(null))
    }

    @Test
    fun `the cities are sorted by name, whatever the case and the accents`() {
        val names = listOf("Zurich", "Évreux", "paris", "Fès", "Amsterdam", "Oslo")

        val sorted = names.map { City(it, 0.0) }.alphabetical(Collator.getInstance(Locale.ENGLISH))

        assertEquals(
            listOf("Amsterdam", "Évreux", "Fès", "Oslo", "paris", "Zurich"),
            sorted.map { it.name },
        )
    }
}
