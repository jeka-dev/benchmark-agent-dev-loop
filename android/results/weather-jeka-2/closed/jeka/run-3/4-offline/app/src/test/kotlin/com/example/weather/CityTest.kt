package com.example.weather

import java.util.Locale
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CityTest {

    private fun text(temperature: Double?) = City("Paris", temperature).temperatureText

    private fun sorted(vararg names: String) =
        names.map { City(it, 0.0) }.sortedAlphabetically(Locale.ENGLISH).map { it.name }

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
    fun `temperature just below zero has no minus sign`() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun `cities are sorted alphabetically whatever the case and the accents`() {
        assertEquals(
            listOf("amsterdam", "Berlin", "Évreux", "Evry", "Zurich"),
            sorted("Zurich", "Evry", "Berlin", "Évreux", "amsterdam"),
        )
    }

    @Test
    fun `answer of the server is parsed`() {
        assertEquals(
            listOf(City("Paris", 12.4), City("Oslo", -3.0)),
            parseCities(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Oslo", "temperature": -3, "sky": "snow"}]"""
            ),
        )
        assertEquals(emptyList<City>(), parseCities("[]"))
    }

    @Test
    fun `answer that is not a list of cities is rejected`() {
        assertThrows(SerializationException::class.java) { parseCities("<html>") }
        assertThrows(SerializationException::class.java) { parseCities("""[{"name": "Paris"}]""") }
    }

    @Test
    fun `unknown temperature is an en dash`() {
        assertEquals("\u2013", text(null))
    }

    @Test
    fun `null temperature does not prevent from reading the cities`() {
        assertEquals(
            listOf(City("Paris", null), City("Oslo", -3.0)),
            parseCities(
                """[{"name": "Paris", "temperature": null, "sky": "rain"},
                    {"name": "Oslo", "temperature": -3, "sky": "snow"}]"""
            ),
        )
    }
}
