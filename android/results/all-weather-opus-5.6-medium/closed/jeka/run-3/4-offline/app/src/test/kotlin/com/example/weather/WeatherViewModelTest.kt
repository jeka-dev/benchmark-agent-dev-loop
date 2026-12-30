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

    /** The requests received, that each test answers when it wants. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    private class MemoryStore(var saved: List<City> = emptyList()) : CitiesStore {
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    private val store = MemoryStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities at start, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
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
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)
        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
        viewModel.refresh()
        assertEquals("still shown while requesting", true, viewModel.state.value.noConnection)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `late answer of a former request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        succeed(oslo)
        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private val rome = City("Rome", 21.5)
    private val zurich = City("Zurich", 8.0)

    @Test
    fun `beyond the limit, shows the first cities in alphabetical order, and that there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(zurich, rome, paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris, rome), moreInPaidVersion = true), viewModel.state.value)
    }

    @Test
    fun `at the limit, there are no more cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(rome, paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `without limit, shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        succeed(zurich, rome, paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris, rome, zurich)), viewModel.state.value)
    }

    @Test
    fun `failure keeps telling that there are more cities, until an answer has no more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(zurich, rome, paris, oslo)
        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(oslo, paris, rome), true, noConnection = true), viewModel.state.value)
        viewModel.refresh()
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `without connection at start, shows the last cities received`() {
        WeatherViewModel(source, store, maxCities = 3)
        succeed(paris, oslo)

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        assertEquals("while requesting", WeatherState(listOf(oslo, paris)), restarted.state.value)
        fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), restarted.state.value)
        restarted.refresh()
        succeed(rome)
        assertEquals(WeatherState(listOf(rome)), restarted.state.value)
    }

    @Test
    fun `last cities received are limited as the others`() {
        store.saved = listOf(zurich, rome, paris, oslo)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        fail()
        assertEquals(WeatherState(listOf(oslo, paris, rome), true, noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities saved`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)
        viewModel.refresh()
        fail()
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `slow reading of the last cities never replaces the new ones`() {
        val reading = CompletableDeferred<List<City>>()
        val slowStore = object : CitiesStore {
            override suspend fun load() = reading.await()
            override suspend fun save(cities: List<City>) = Unit
        }
        val viewModel = WeatherViewModel(source, slowStore, maxCities = 3)
        viewModel.refresh()
        reading.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
