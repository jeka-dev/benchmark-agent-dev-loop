package com.example.weather

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun useEnglish() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText()

    private fun sorted(vararg names: String) =
        names.map { City(it, 0.0) }.alphabetical().map { it.name }

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("12 °C", text(12.0))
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
    fun `temperature does not depend on the language of the device`() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        assertEquals("12 °C", text(12.4))
    }

    @Test
    fun `cities are in alphabetical order`() {
        assertEquals(listOf("Berlin", "Madrid", "Paris"), sorted("Paris", "Berlin", "Madrid"))
    }

    @Test
    fun `accents and case do not change the order`() {
        assertEquals(
            listOf("amsterdam", "Berlin", "Évry", "Zagreb"),
            sorted("Zagreb", "Évry", "amsterdam", "Berlin"),
        )
    }

    @Test
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", text(null))
    }
}
