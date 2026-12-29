package com.example.weather

import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText()

    private fun sorted(vararg names: String) =
        names.map { City(it, 0.0) }
            .sortedAlphabetically(Collator.getInstance(Locale.ENGLISH))
            .map { it.name }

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
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", text(null))
    }

    @Test
    fun `cities are in alphabetical order`() {
        assertEquals(listOf("Berlin", "Oslo", "Paris"), sorted("Paris", "Berlin", "Oslo"))
    }

    @Test
    fun `alphabetical order goes past case and accents`() {
        assertEquals(
            listOf("amsterdam", "Berlin", "Évora", "Florence", "Zürich"),
            sorted("Zürich", "Florence", "Évora", "Berlin", "amsterdam"),
        )
    }
}
