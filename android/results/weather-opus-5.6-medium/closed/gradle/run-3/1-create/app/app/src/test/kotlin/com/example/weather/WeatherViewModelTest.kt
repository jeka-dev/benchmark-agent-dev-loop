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

    /** Every request made, in order; each one waits until the test answers it. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
    private fun fail() = requests.last().completeExceptionally(IOException("unreachable"))

    @Test
    fun `cities are requested at start and shown in alphabetical order`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `failure of the first request is reported`() {
        val viewModel = WeatherViewModel(source)
        fail()
        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and is reported until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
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
    fun `a late answer does not replace the one of a newer request`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
