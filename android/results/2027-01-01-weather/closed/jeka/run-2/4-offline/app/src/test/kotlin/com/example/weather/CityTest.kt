package com.example.weather

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CityTest {

    private fun text(temperature: Double?) = City("Paris", temperature, "rain").temperatureText

    private fun sorted(vararg names: String) =
        names.map { City(it, 0.0) }.inAlphabeticalOrder(Locale.ENGLISH).map { it.name }

    @Test
    fun temperatureIsRoundedToTheNearestInteger() {
        assertEquals("12 °C", text(12.4))
        assertEquals("13 °C", text(12.5))
        assertEquals("13 °C", text(12.6))
        assertEquals("12 °C", text(12.0))
    }

    @Test
    fun negativeTemperatureIsRoundedToTheNearestInteger() {
        assertEquals("-3 °C", text(-3.4))
        assertEquals("-4 °C", text(-3.6))
    }

    @Test
    fun temperatureJustBelowZeroHasNoMinusSign() {
        assertEquals("0 °C", text(-0.4))
    }

    @Test
    fun unknownTemperatureIsAnEnDash() {
        assertEquals("\u2013", text(null))
    }

    @Test
    fun citiesAreInAlphabeticalOrder() {
        assertEquals(listOf("Berlin", "Oslo", "Paris"), sorted("Paris", "Berlin", "Oslo"))
    }

    @Test
    fun alphabeticalOrderIgnoresCaseAndAccents() {
        assertEquals(
            listOf("Dublin", "Évry", "florence", "Zurich"),
            sorted("Zurich", "florence", "Évry", "Dublin"),
        )
    }
}
