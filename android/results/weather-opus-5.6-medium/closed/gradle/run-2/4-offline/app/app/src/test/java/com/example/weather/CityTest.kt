package com.example.weather

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setLocale() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    private fun text(temperature: Double) = City("Paris", temperature).temperatureText()

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("20 °C", text(20.0))
    }

    @Test
    fun `negative temperature is rounded to the nearest integer`() {
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", City("Paris", null).temperatureText())
    }

    @Test
    fun `cities are sorted alphabetically whatever their case and accents`() {
        val names = listOf("Zurich", "Évreux", "paris", "Oslo", "Florence", "Amiens")
        assertEquals(
            listOf("Amiens", "Évreux", "Florence", "Oslo", "paris", "Zurich"),
            names.map { City(it, 0.0) }.sortedAlphabetically().map { it.name },
        )
    }
}
