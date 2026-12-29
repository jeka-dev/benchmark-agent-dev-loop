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
    private val oslo = City("Oslo", -3.0)

    /** The requests received, that each test answers when it wants. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(paris.copy(temperature = 20.0))

        assertEquals(
            WeatherState(listOf(paris.copy(temperature = 20.0))),
            viewModel.state.value,
        )
    }

    @Test
    fun `a first request that fails shows the error`() {
        val viewModel = WeatherViewModel(source)
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and the error stays until a request succeeds`() {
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
    fun `the answer of a request replaced by a newer one is ignored`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
