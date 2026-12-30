package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("-3 °C", text(-2.6))
        assertEquals("-2 °C", text(-2.4))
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
    fun `cities are in alphabetical order, whatever the case and the accents`() {
        val cities = listOf("Zurich", "Évry", "paris", "Oslo", "Florence", "Amsterdam").map { City(it, 0.0) }

        assertEquals(
            listOf("Amsterdam", "Évry", "Florence", "Oslo", "paris", "Zurich"),
            cities.alphabetical().map { it.name },
        )
    }
}
