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

@OptIn(ExperimentalCoroutinesApi::class)
class PaidEditionTest {

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun state(vararg names: String) =
        WeatherViewModel({ names.map { City(it, 0.0) } }, MemoryCityStore(), CITY_LIMIT).state.value

    private fun WeatherState.names() = cities.map { it.name }

    @Test
    fun `application id is the one of the edition`() {
        assertEquals("com.example.weather.paid", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `all the cities are shown`() {
        val state = state("Paris", "Rome", "Berlin", "Oslo", "Zurich")
        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome", "Zurich"), state.names())
        assertEquals(false, state.hasMoreCities)
    }
}
