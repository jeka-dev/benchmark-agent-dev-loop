package com.example.weather

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun useEnglish() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    private fun textOf(temperature: Double?) = City("Paris", temperature).temperatureText()

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", textOf(12.4))
        assertEquals("13 °C", textOf(12.5))
        assertEquals("13 °C", textOf(12.6))
        assertEquals("20 °C", textOf(20.0))
    }

    @Test
    fun `temperature below zero is rounded to the nearest integer`() {
        assertEquals("-3 °C", textOf(-3.4))
        assertEquals("-4 °C", textOf(-3.6))
    }

    @Test
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", textOf(-0.4))
    }

    @Test
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", textOf(null))
    }

    private fun sorted(vararg names: String) =
        names.map { City(it, 0.0) }.sortedAlphabetically().map { it.name }

    @Test
    fun `cities are in alphabetical order`() {
        assertEquals(listOf("Berlin", "Oslo", "Paris"), sorted("Paris", "Berlin", "Oslo"))
    }

    @Test
    fun `case and accents do not change the alphabetical order`() {
        assertEquals(
            listOf("Amsterdam", "berlin", "Édimbourg", "Zurich"),
            sorted("Zurich", "Édimbourg", "berlin", "Amsterdam"),
        )
    }
}
