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

/** The rules of the free edition, with its real settings. */
@OptIn(ExperimentalCoroutinesApi::class)
class FreeEditionTest {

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
        assertEquals("com.example.weather.free", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `shows the first three cities, and tells there are more`() {
        val state = shown("Rome", "Paris", "Berlin", "Madrid")
        assertEquals(listOf("Berlin", "Madrid", "Paris"), state.cities.map { it.name })
        assertEquals(true, state.moreInPaidVersion)
    }

    @Test
    fun `three cities are all shown, and there are no more`() {
        val state = shown("Paris", "Berlin", "Madrid")
        assertEquals(listOf("Berlin", "Madrid", "Paris"), state.cities.map { it.name })
        assertEquals(false, state.moreInPaidVersion)
    }
}
