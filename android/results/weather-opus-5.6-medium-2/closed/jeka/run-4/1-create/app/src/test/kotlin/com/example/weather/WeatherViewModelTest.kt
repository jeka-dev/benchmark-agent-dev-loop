package com.example.weather

import java.io.IOException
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

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    private val paris = City("Paris", 12.4)
    private val lyon = City("Lyon", 15.0)

    /** The requests received, in order, for the tests to answer. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val api = WeatherApi { CompletableDeferred<List<City>>().also { requests += it }.await() }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException("no network"))

    @Test
    fun `requests the cities at start, and shows them in alphabetical order`() {
        val viewModel = WeatherViewModel(api)
        assertEquals(1, requests.size)
        succeed(paris, lyon)
        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(api)
        succeed(paris)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(lyon)
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(api)
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(api)
        succeed(paris)

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        succeed(lyon)
        assertEquals(WeatherState(listOf(lyon), noConnection = false), viewModel.state.value)
    }

    @Test
    fun `an older request doesn't overwrite the result of the last one`() {
        val viewModel = WeatherViewModel(api)
        viewModel.refresh()
        succeed(lyon)
        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }
}
