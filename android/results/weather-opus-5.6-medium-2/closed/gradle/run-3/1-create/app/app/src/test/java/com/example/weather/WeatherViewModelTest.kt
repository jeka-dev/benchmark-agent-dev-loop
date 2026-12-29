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

    /** The requests received, answered by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `cities are requested at start, and sorted`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests.last().complete(listOf(paris, lyon))

        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source)
        requests.last().complete(listOf(paris))

        viewModel.refresh()
        assertEquals(2, requests.size)
        requests.last().complete(listOf(lyon))

        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `a failure at start is reported`() {
        val viewModel = WeatherViewModel(source)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and is reported until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        requests.last().complete(listOf(paris))

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        requests.last().complete(listOf(lyon))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `the last request wins over the one in progress`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        val (first, second) = requests

        second.complete(listOf(lyon))
        first.complete(listOf(paris))

        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }
}
