package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    @Test
    fun temperatureIsRoundedToTheNearestInteger() {
        assertEquals("12 °C", City("Paris", 12.4).temperatureText())
        assertEquals("13 °C", City("Paris", 12.5).temperatureText())
        assertEquals("13 °C", City("Paris", 12.6).temperatureText())
        assertEquals("20 °C", City("Paris", 20.0).temperatureText())
    }

    @Test
    fun temperatureBelowZeroIsRoundedToTheNearestInteger() {
        assertEquals("-3 °C", City("Oslo", -3.4).temperatureText())
        assertEquals("-4 °C", City("Oslo", -3.6).temperatureText())
        assertEquals("0 °C", City("Oslo", -0.4).temperatureText())
    }

    @Test
    fun citiesAreInAlphabeticalOrderWhateverCaseAndAccents() {
        val cities = listOf("Zurich", "Évry", "paris", "Oslo", "Florence", "Amsterdam").map { City(it, 0.0) }

        assertEquals(
            listOf("Amsterdam", "Évry", "Florence", "Oslo", "paris", "Zurich"),
            cities.sortedByName().map { it.name },
        )
    }

    @Test
    fun unknownTemperatureIsAnEnDash() {
        assertEquals("\u2013", City("Oslo", null).temperatureText())
    }
}
