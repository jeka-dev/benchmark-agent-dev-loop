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
class FreeEditionTest {

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun stateFor(vararg names: String) =
        WeatherViewModel({ names.map { City(it, 0.0) } }, MemoryCitiesStore(), CITY_LIMIT).state.value

    private fun state(vararg names: String, moreCities: Boolean) =
        WeatherState(names.map { City(it, 0.0) }, moreCities = moreCities)

    @Test
    fun `application id`() = assertEquals("com.example.weather.free", BuildConfig.APPLICATION_ID)

    @Test
    fun `only the first three cities are shown when there are more`() =
        assertEquals(state("Amiens", "Lyon", "Oslo", moreCities = true), stateFor("Paris", "Oslo", "Lyon", "Amiens"))

    @Test
    fun `three cities are all there is to show`() =
        assertEquals(state("Lyon", "Oslo", "Paris", moreCities = false), stateFor("Paris", "Oslo", "Lyon"))
}
