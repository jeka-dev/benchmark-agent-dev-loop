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

    /** The requests received, in order, for the tests to answer. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val api = WeatherApi { CompletableDeferred<List<City>>().also { requests += it }.await() }

    private val store = object : CityStore {
        var cities = emptyList<City>()
        override suspend fun load() = cities
        override suspend fun save(cities: List<City>) {
            this.cities = cities
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException("no network"))

    @Test
    fun `requests the cities at start, and shows them in alphabetical order`() {
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        assertEquals(1, requests.size)
        succeed(paris, lyon)
        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        succeed(paris)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(lyon)
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        succeed(paris)

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        succeed(lyon)
        assertEquals(WeatherState(listOf(lyon), noConnection = false), viewModel.state.value)
    }

    @Test
    fun `an older request doesn't overwrite the result of the last one`() {
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        viewModel.refresh()
        succeed(lyon)
        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    private val nice = City("Nice", 20.0)
    private val brest = City("Brest", 11.0)

    @Test
    fun `a limited edition shows the first cities in alphabetical order, and tells there are more`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        succeed(paris, nice, lyon, brest)
        assertEquals(WeatherState(listOf(brest, lyon, nice), hasMoreCities = true), viewModel.state.value)
    }

    @Test
    fun `a limited edition doesn't tell there are more cities when it shows them all`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        succeed(paris, nice, lyon)
        assertEquals(WeatherState(listOf(lyon, nice, paris), hasMoreCities = false), viewModel.state.value)
    }

    @Test
    fun `a limited edition follows the number of cities at each refresh, and keeps all on a failure`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        succeed(paris, nice, lyon, brest)

        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(listOf(brest, lyon, nice), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )

        viewModel.refresh()
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `without connection, the last cities received are shown at start`() {
        WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        succeed(paris, lyon)

        val reopened = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        assertEquals(WeatherState(listOf(lyon, paris)), reopened.state.value)
        fail()
        assertEquals(WeatherState(listOf(lyon, paris), noConnection = true), reopened.state.value)
    }

    @Test
    fun `a failure keeps the cities stored, and a success replaces them`() {
        store.cities = listOf(paris)
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        fail()
        assertEquals(listOf(paris), store.cities)

        viewModel.refresh()
        succeed(lyon)
        assertEquals(listOf(lyon), store.cities)
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `a limited edition still tells there are more cities, without connection`() {
        store.cities = listOf(paris, nice, lyon, brest)
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        fail()
        assertEquals(
            WeatherState(listOf(brest, lyon, nice), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )
    }
}
