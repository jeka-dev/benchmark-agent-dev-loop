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
class WeatherViewModelTest {

    private val paris = City("Paris", 12.4)
    private val oslo = City("Oslo", -3.0)

    private val api = FakeWeatherApi()
    private lateinit var viewModel: WeatherViewModel

    @Before
    fun start() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = WeatherViewModel(api)
    }

    @After
    fun stop() = Dispatchers.resetMain()

    private fun assertState(vararg cities: City, noConnection: Boolean) =
        assertEquals(WeatherState(cities.toList(), noConnection), viewModel.state.value)

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        assertEquals(1, api.requests.size)
        assertState(noConnection = false)
        api.succeed(paris, oslo)
        assertState(oslo, paris, noConnection = false)
    }

    @Test
    fun `refresh replaces the cities`() {
        api.succeed(paris)
        viewModel.refresh()
        assertEquals(2, api.requests.size)
        api.succeed(oslo)
        assertState(oslo, noConnection = false)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        api.fail()
        assertState(noConnection = true)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        api.succeed(paris)
        viewModel.refresh()
        api.fail()
        assertState(paris, noConnection = true)

        viewModel.refresh()
        assertState(paris, noConnection = true)
        api.succeed(oslo)
        assertState(oslo, noConnection = false)
    }

    @Test
    fun `a former request can't overwrite the last one`() {
        viewModel.refresh()
        api.succeed(oslo)
        api.requests.first().complete(listOf(paris))
        assertState(oslo, noConnection = false)
    }
}
