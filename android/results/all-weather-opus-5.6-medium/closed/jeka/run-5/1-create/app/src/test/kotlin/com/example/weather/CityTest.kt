package com.example.weather

import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CityTest {

    @Test
    fun `parses the answer of the server`() {
        val cities = parseCities("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3}]""")

        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), cities)
    }

    @Test
    fun `refuses an answer that is not a list of cities`() {
        for (text in listOf("", "<html>", "{}", """[{"name": "Paris"}]""")) {
            assertThrows(text, SerializationException::class.java) { parseCities(text) }
        }
    }

    @Test
    fun `rounds the temperature to the nearest integer`() {
        val expected = mapOf(12.4 to 12, 12.5 to 13, 12.6 to 13, 0.0 to 0, -0.4 to 0, -3.4 to -3, -3.6 to -4)

        assertEquals(expected, expected.mapValues { (temperature, _) -> City("Paris", temperature).roundedTemperature })
    }

    @Test
    fun `sorts in alphabetical order, whatever the case and the accents`() {
        val cities = listOf("Paris", "london", "Évry", "Zurich", "Berlin").map { City(it, 0.0) }

        assertEquals(listOf("Berlin", "Évry", "london", "Paris", "Zurich"), cities.inAlphabeticalOrder().map { it.name })
    }
}
