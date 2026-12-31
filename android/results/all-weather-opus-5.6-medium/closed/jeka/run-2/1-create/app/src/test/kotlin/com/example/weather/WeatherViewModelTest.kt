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

    private val oslo = City("Oslo", -3.0)
    private val paris = City("Paris", 12.4)

    /** The requests received so far, answered by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, oslo))

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = WeatherViewModel(source)
        requests[0].complete(listOf(paris, oslo))

        viewModel.refresh()
        requests[1].complete(listOf(paris))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a failure of the first request shows no connection`() {
        val viewModel = WeatherViewModel(source)
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        requests[0].complete(listOf(oslo))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(oslo), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(oslo), noConnection = true), viewModel.state.value)

        requests[2].complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `an older request does not overwrite the last one`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        requests[1].complete(listOf(paris))
        requests[0].complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
