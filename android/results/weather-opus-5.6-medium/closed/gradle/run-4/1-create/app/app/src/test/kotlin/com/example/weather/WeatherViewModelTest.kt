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

    private val lima = City("Lima", 19.0)
    private val oslo = City("Oslo", -3.6)
    private val paris = City("Paris", 12.4)

    /** The requests received, each to be answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val source = CitiesSource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities when it starts`() {
        val viewModel = WeatherViewModel(source)

        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `shows the cities in alphabetical order`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris, lima, oslo)

        assertEquals(WeatherState(listOf(lima, oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris, lima)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a request that fails keeps the cities`() {
        val viewModel = WeatherViewModel(source)
        succeed(paris)
        viewModel.refresh()
        fail()

        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        fail()
        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)
        succeed(paris)

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `an older request does not overwrite a newer one`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        succeed(paris)
        requests.first().complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
