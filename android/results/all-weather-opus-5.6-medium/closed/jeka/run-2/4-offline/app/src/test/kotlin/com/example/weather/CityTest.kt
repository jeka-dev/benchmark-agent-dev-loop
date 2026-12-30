package com.example.weather

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setLocale() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("20 °C", text(20.0))
    }

    @Test
    fun `temperature below zero is rounded to the nearest integer`() {
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun `temperature just below zero has no sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `an unknown temperature is an en dash`() {
        assertEquals("\u2013", text(null))
    }

    @Test
    fun `cities are in alphabetical order, whatever the case and the accents`() {
        val names = listOf("Paris", "Évry", "berlin", "Zurich", "Amsterdam", "Faro")

        val sorted = names.map { City(it, 0.0) }.inAlphabeticalOrder().map { it.name }

        assertEquals(listOf("Amsterdam", "berlin", "Évry", "Faro", "Paris", "Zurich"), sorted)
    }

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText
}
