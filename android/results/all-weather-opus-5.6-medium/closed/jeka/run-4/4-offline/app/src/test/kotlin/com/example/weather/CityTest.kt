package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun text(temperature: Double) = City("Paris", temperature).temperatureText()

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `cities are in alphabetical order, whatever the case and the accents`() {
        val names = listOf("Zurich", "Évry", "paris", "Lyon", "Faro", "Dublin")

        val sorted = names.map { City(it, 0.0) }.sortedByName().map { it.name }

        assertEquals(listOf("Dublin", "Évry", "Faro", "Lyon", "paris", "Zurich"), sorted)
    }

    @Test
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", City("Paris", null).temperatureText())
    }
}
