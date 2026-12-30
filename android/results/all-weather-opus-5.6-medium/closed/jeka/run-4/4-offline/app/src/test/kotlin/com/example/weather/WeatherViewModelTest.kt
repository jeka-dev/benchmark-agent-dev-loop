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

    /** The requests received, in order, for the test to answer. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val store = MemoryCityStore()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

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
    fun `refresh replaces the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)

        viewModel.refresh()
        succeed(oslo)

        assertEquals(2, requests.size)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a failure at start shows the error`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and the error stays until a success`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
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
    fun `the answer of a replaced request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        succeed(paris)

        requests.first().complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    private val lyon = City("Lyon", 15.0)
    private val rome = City("Rome", 20.5)

    @Test
    fun `free edition shows the first three cities in alphabetical order, and that there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(rome, paris, oslo, lyon)

        assertEquals(WeatherState(listOf(lyon, oslo, paris), hasMoreCities = true), viewModel.state.value)
    }

    @Test
    fun `free edition has nothing more with exactly three cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris, oslo, lyon)

        assertEquals(WeatherState(listOf(lyon, oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `free edition keeps telling that there are more after a failure, until fewer cities come`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(rome, paris, oslo, lyon)

        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(listOf(lyon, oslo, paris), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )

        viewModel.refresh()
        succeed(rome)
        assertEquals(WeatherState(listOf(rome)), viewModel.state.value)
    }

    @Test
    fun `paid edition shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        succeed(rome, paris, oslo, lyon)

        assertEquals(WeatherState(listOf(lyon, oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `shows the last cities received when it is opened without connection`() {
        WeatherViewModel(source, store, maxCities = 3)
        succeed(rome, paris, oslo, lyon)

        val reopened = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(lyon, oslo, paris), hasMoreCities = true), reopened.state.value)

        fail()
        assertEquals(
            WeatherState(listOf(lyon, oslo, paris), noConnection = true, hasMoreCities = true),
            reopened.state.value,
        )
    }

    @Test
    fun `stores all the cities received, and a failure keeps them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(rome, paris, oslo, lyon)
        viewModel.refresh()
        fail()

        assertEquals(setOf(rome, paris, oslo, lyon), store.cities.toSet())
    }

    @Test
    fun `cities stored late do not replace the answer of the server`() {
        val stored = CompletableDeferred<List<City>>()
        val slowStore = object : CityStore {
            override suspend fun load() = stored.await()
            override suspend fun save(cities: List<City>) = Unit
        }
        val viewModel = WeatherViewModel(source, slowStore, maxCities = 3)
        viewModel.refresh()

        stored.complete(listOf(oslo))
        succeed(paris)

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
