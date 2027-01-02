package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CityTest {

    private fun text(temperature: Double) = City("Paris", temperature).temperatureText

    private fun sorted(vararg names: String) = names.map { City(it, 0.0) }.inAlphabeticalOrder().map { it.name }

    @Test
    fun `temperature is rounded to the nearest integer`() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("12 °C", text(12.0))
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
    fun `cities are in alphabetical order`() {
        assertEquals(listOf("Berlin", "Oslo", "Paris"), sorted("Paris", "Berlin", "Oslo"))
    }

    @Test
    fun `order ignores accents and case`() {
        assertEquals(listOf("amiens", "Évreux", "Paris", "Zurich"), sorted("Zurich", "Évreux", "Paris", "amiens"))
    }

    @Test
    fun `answer of the server is read`() {
        assertEquals(
            listOf(City("Paris", 12.4), City("Oslo", -3.0)),
            parseCities("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3}]"""),
        )
        assertEquals(emptyList<City>(), parseCities("[]"))
    }

    @Test
    fun `unexpected answer is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { parseCities("<html>") }
        assertThrows(IllegalArgumentException::class.java) { parseCities("""[{"name": "Paris"}]""") }
    }
}
