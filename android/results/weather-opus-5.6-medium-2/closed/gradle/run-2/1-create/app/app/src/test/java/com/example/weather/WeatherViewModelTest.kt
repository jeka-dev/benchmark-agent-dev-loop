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

    /** One entry for each request made, answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val paris = City("Paris", 12.4)
    private val berlin = City("Berlin", 8.0)

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun viewModel() = WeatherViewModel {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities when it starts`() {
        val viewModel = viewModel()
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `shows the cities in alphabetical order`() {
        val viewModel = viewModel()
        succeed(paris, berlin)
        assertEquals(WeatherState(listOf(berlin, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = viewModel()
        succeed(paris)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(berlin)
        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `first request failing shows no connection`() {
        val viewModel = viewModel()
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities on screen`() {
        val viewModel = viewModel()
        succeed(paris)
        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val viewModel = viewModel()
        fail()
        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `answer to an older request is ignored`() {
        val viewModel = viewModel()
        viewModel.refresh()
        succeed(paris)
        requests.first().complete(listOf(berlin))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
