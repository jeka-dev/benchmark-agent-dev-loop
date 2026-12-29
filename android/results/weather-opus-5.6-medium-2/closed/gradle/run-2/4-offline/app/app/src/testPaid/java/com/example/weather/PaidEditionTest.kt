package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The rules of the paid edition, with its real settings. */
@OptIn(ExperimentalCoroutinesApi::class)
class PaidEditionTest {

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun shown(vararg names: String): WeatherState {
        val cities = names.map { City(it, 10.0) }
        return WeatherViewModel(BuildConfig.CITY_LIMIT, FakeCityStore()) { cities }.state.value
    }

    @Test
    fun `application id`() {
        assertEquals("com.example.weather.paid", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `shows all the cities, and never tells there are more`() {
        val names = List(100) { "City %03d".format(it) }
        val state = shown(*names.toTypedArray())
        assertEquals(names, state.cities.map { it.name })
        assertEquals(false, state.moreInPaidVersion)
    }
}
