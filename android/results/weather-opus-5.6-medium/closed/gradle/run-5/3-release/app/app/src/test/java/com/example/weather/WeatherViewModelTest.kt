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

    /** The requests received, in order: each test answers them when it wants to. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private fun viewModel(cityLimit: Int? = null) = WeatherViewModel(source, cityLimit)

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `cities are requested at start and shown in alphabetical order`() {
        val viewModel = viewModel()
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = viewModel()
        succeed(paris)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = viewModel()
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and no connection stays until a success`() {
        val viewModel = viewModel()
        succeed(paris)

        viewModel.refresh()
        fail()
        val failed = WeatherState(listOf(paris), noConnection = true)
        assertEquals(failed, viewModel.state.value)

        viewModel.refresh()
        assertEquals(failed, viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `late answer to a replaced request is ignored`() {
        val viewModel = viewModel()
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `limit keeps the first cities in alphabetical order`() {
        val viewModel = viewModel(cityLimit = 1)
        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo), hasMoreCities = true), viewModel.state.value)
    }

    @Test
    fun `there are no more cities when the limit is just reached`() {
        val viewModel = viewModel(cityLimit = 2)
        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `failure keeps the information that there are more cities`() {
        val viewModel = viewModel(cityLimit = 1)
        succeed(paris, oslo)

        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(listOf(oslo), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `there are no more cities once an answer fits in the limit`() {
        val viewModel = viewModel(cityLimit = 1)
        succeed(paris, oslo)

        viewModel.refresh()
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
