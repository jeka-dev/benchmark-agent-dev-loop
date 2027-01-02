package com.example.weather

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CityTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setLocale() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    @Test
    fun temperatureIsRoundedToTheNearestInteger() {
        assertEquals("12 °C", City("Paris", 12.4).temperatureText())
        assertEquals("13 °C", City("Paris", 12.5).temperatureText())
        assertEquals("13 °C", City("Paris", 12.6).temperatureText())
        assertEquals("20 °C", City("Paris", 20.0).temperatureText())
    }

    @Test
    fun negativeTemperatureIsRoundedToTheNearestInteger() {
        assertEquals("-3 °C", City("Oslo", -3.4).temperatureText())
        assertEquals("-4 °C", City("Oslo", -3.6).temperatureText())
    }

    @Test
    fun temperatureJustBelowZeroHasNoSign() {
        assertEquals("0 °C", City("Oslo", -0.4).temperatureText())
    }

    @Test
    fun citiesAreInAlphabeticalOrder() {
        assertEquals(listOf("Lyon", "Oslo", "Paris"), sorted("Paris", "Lyon", "Oslo"))
    }

    @Test
    fun alphabeticalOrderIgnoresCaseAndAccents() {
        assertEquals(listOf("amsterdam", "Berlin", "Évry", "Zurich"), sorted("Zurich", "Évry", "amsterdam", "Berlin"))
    }

    private fun sorted(vararg names: String) = names.map { City(it, 0.0) }.alphabetical().map { it.name }

    @Test
    fun unknownTemperatureIsAnEnDash() {
        assertEquals("\u2013", City("Lyon", null).temperatureText())
    }
}
