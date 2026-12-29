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

    private val paris = City("Paris", 12.4)
    private val oslo = City("Oslo", -3.0)

    /** The requests received, each one to be answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val service = CityService {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities at start and sorts them`() {
        val viewModel = WeatherViewModel(service)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val viewModel = WeatherViewModel(service)
        succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(paris.copy(temperature = 15.0))

        assertEquals(WeatherState(listOf(City("Paris", 15.0))), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = WeatherViewModel(service)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and no connection stays until a success`() {
        val viewModel = WeatherViewModel(service)
        succeed(paris)

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a late answer to a former request is ignored`() {
        val viewModel = WeatherViewModel(service)
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
