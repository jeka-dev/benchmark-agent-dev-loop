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

    /** One entry per request received, to be answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = FakeCityStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities at start and sorts them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        fail()
        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)
        viewModel.refresh()
        fail()
        val failed = WeatherState(listOf(paris), noConnection = true)
        assertEquals(failed, viewModel.state.value)

        viewModel.refresh()
        assertEquals("still shown while requesting", failed, viewModel.state.value)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `late answer of an older request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        succeed(oslo)
        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private val berlin = City("Berlin", 8.0)
    private val rome = City("Rome", 20.0)

    @Test
    fun `only the first cities in alphabetical order are shown when there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(rome, paris, oslo, berlin)
        val limited = WeatherState(listOf(berlin, oslo, paris), moreCities = true)
        assertEquals(limited, viewModel.state.value)

        viewModel.refresh()
        fail()
        assertEquals(limited.copy(noConnection = true), viewModel.state.value)

        viewModel.refresh()
        succeed(rome, paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `all the cities are shown without limit`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        succeed(rome, paris, oslo, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `last cities received are shown at start, until the request succeeds`() {
        store.cities = listOf(rome, paris, oslo, berlin)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        val last = WeatherState(listOf(berlin, oslo, paris), moreCities = true)
        assertEquals("while requesting", last, viewModel.state.value)
        fail()
        assertEquals(last.copy(noConnection = true), viewModel.state.value)
        viewModel.refresh()
        succeed(rome)
        assertEquals(WeatherState(listOf(rome)), viewModel.state.value)
    }

    @Test
    fun `all the cities received are saved, and a failure keeps them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        val received = listOf(rome, paris, oslo, berlin)
        succeed(*received.toTypedArray())
        assertEquals(received, store.cities)
        viewModel.refresh()
        fail()
        assertEquals(received, store.cities)
    }

    @Test
    fun `refresh while the last cities are loaded still shows them`() {
        store.cities = listOf(paris)
        store.loading = CompletableDeferred()
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        store.loading!!.complete(Unit)
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }
}
