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

    /** One entry per request made, completed by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = MemoryCitiesStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `cities are requested at start and sorted`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        succeed(paris)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and the message stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        succeed(paris)

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `an older request does not overwrite the latest one`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        viewModel.refresh()
        succeed(oslo)
        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `only the first cities in alphabetical order are shown when there are more than the limit`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = 1)
        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo), moreCities = true), viewModel.state.value)
    }

    @Test
    fun `there are no more cities when they are as many as the limit`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = 2)
        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `failure keeps the limited cities and the mention that there are more`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = 1)
        succeed(paris, oslo)
        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(listOf(oslo), noConnection = true, moreCities = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `cities received are saved, all of them`() {
        WeatherViewModel(source, store, cityLimit = 1)
        succeed(paris, oslo)
        assertEquals(setOf(paris, oslo), store.cities?.toSet())
    }

    @Test
    fun `failure does not change the saved cities`() {
        store.cities = listOf(paris)
        WeatherViewModel(source, store, cityLimit = null)
        fail()
        assertEquals(listOf(paris), store.cities)
    }

    @Test
    fun `saved cities are shown at start, with no connection once the request fails`() {
        store.cities = listOf(paris, oslo)
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `the limit applies to the saved cities`() {
        store.cities = listOf(paris, oslo)
        val viewModel = WeatherViewModel(source, store, cityLimit = 1)
        fail()
        assertEquals(
            WeatherState(listOf(oslo), noConnection = true, moreCities = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `cities received replace the saved ones`() {
        store.cities = listOf(paris)
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), store.cities)
    }
}
