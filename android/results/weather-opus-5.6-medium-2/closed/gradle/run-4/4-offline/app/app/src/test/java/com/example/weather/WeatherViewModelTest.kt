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

    /** The requests received, that each test answers when it wants. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private class MemoryStore(var saved: List<City> = emptyList()) : CityStore {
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
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(paris.copy(temperature = 20.0))

        assertEquals(
            WeatherState(listOf(paris.copy(temperature = 20.0))),
            viewModel.state.value,
        )
    }

    @Test
    fun `a first request that fails shows the error`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and the error stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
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
    fun `the answer of a request replaced by a newer one is ignored`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun cities(names: String) = names.map { City(it.toString(), 1.0) }.toTypedArray()

    @Test
    fun `with a limit, only the first cities in alphabetical order are shown`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = 3)
        succeed(*cities("DBAC"))
        assertEquals(
            WeatherState(cities("ABC").toList(), citiesLeftOut = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `with a limit that is not exceeded, no city is left out`() {
        for (names in listOf("", "AB", "ABC")) {
            val viewModel = WeatherViewModel(source, store, cityLimit = 3)
            succeed(*cities(names))
            assertEquals(WeatherState(cities(names).toList()), viewModel.state.value)
        }
    }

    @Test
    fun `without a limit, all the cities are shown`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = null)
        succeed(*cities("ABCDEFGH"))
        assertEquals(WeatherState(cities("ABCDEFGH").toList()), viewModel.state.value)
    }

    @Test
    fun `cities are left out or not according to the last success`() {
        val viewModel = WeatherViewModel(source, store, cityLimit = 3)
        succeed(*cities("ABCD"))

        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(cities("ABC").toList(), citiesLeftOut = true, noConnection = true),
            viewModel.state.value,
        )

        viewModel.refresh()
        succeed(*cities("AB"))
        assertEquals(WeatherState(cities("AB").toList()), viewModel.state.value)
    }

    @Test
    fun `the last cities received are shown when it starts, and stay without connection`() {
        WeatherViewModel(source, store, cityLimit = null)
        succeed(paris, oslo)

        val reopened = WeatherViewModel(source, store, cityLimit = null)
        assertEquals(WeatherState(listOf(oslo, paris)), reopened.state.value)

        fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), reopened.state.value)

        reopened.refresh()
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), reopened.state.value)
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `a failure keeps the cities saved`() {
        store.saved = listOf(paris)
        WeatherViewModel(source, store, cityLimit = null)
        fail()
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `the limit applies to the cities saved`() {
        store.saved = cities("DBAC").toList()
        val viewModel = WeatherViewModel(source, store, cityLimit = 3)
        fail()
        assertEquals(
            WeatherState(cities("ABC").toList(), citiesLeftOut = true, noConnection = true),
            viewModel.state.value,
        )
    }
}
