package com.example.weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    private val paris = City("Paris", 12.4, "rain")
    private val oslo = City("Oslo", -3.0, "snow")

    /** The requests received, which each test answers when it wants. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities at start, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(paris.copy(temperature = 20.0))

        assertEquals(WeatherState(listOf(paris.copy(temperature = 20.0))), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = WeatherViewModel(source)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris)

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals("still shown while requesting", true, viewModel.state.value.noConnection)
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `answer of an older request is ignored`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        succeed(paris)

        requests.first().complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
