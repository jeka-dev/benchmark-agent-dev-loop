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

    /** The requests received, which each test answers when it wants. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    private var saved = emptyList<City>()
    private val store = object : CityStore {
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) { saved = cities }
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
        succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(paris.copy(temperature = 20.0))

        assertEquals(WeatherState(listOf(paris.copy(temperature = 20.0))), viewModel.state.value)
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
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `answer of an older request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        succeed(paris)

        requests.first().complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }.toTypedArray()

    private fun WeatherViewModel.names() = state.value.cities.map { it.name }

    @Test
    fun `limited edition shows the first cities in alphabetical order, and that there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(*cities("Rome", "Paris", "Oslo", "Berlin"))

        assertEquals(listOf("Berlin", "Oslo", "Paris"), viewModel.names())
        assertEquals(true, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `limited edition doesn't tell that there are more when it shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(*cities("Rome", "Paris", "Oslo"))

        assertEquals(listOf("Oslo", "Paris", "Rome"), viewModel.names())
        assertEquals(false, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `failure keeps telling that there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(*cities("Rome", "Paris", "Oslo", "Berlin"))
        viewModel.refresh()
        fail()

        assertEquals(listOf("Berlin", "Oslo", "Paris"), viewModel.names())
        assertEquals(true, viewModel.state.value.moreInPaidVersion)
        assertEquals(true, viewModel.state.value.noConnection)
    }

    @Test
    fun `unlimited edition shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        succeed(*cities("Rome", "Paris", "Oslo", "Berlin"))

        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome"), viewModel.names())
        assertEquals(false, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `last cities received are shown at start, with no connection once the request fails`() {
        WeatherViewModel(source, store, maxCities = 3)
        succeed(paris, oslo)

        val reopened = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(oslo, paris)), reopened.state.value)
        fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), reopened.state.value)
    }

    @Test
    fun `failure keeps the saved cities, and a success replaces them`() {
        saved = listOf(paris)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        fail()
        assertEquals(listOf(paris), saved)

        viewModel.refresh()
        succeed(oslo)
        assertEquals(listOf(oslo), saved)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `limit of the edition applies to the saved cities`() {
        saved = cities("Rome", "Paris", "Oslo", "Berlin").toList()
        val limited = WeatherViewModel(source, store, maxCities = 3)
        fail()
        assertEquals(listOf("Berlin", "Oslo", "Paris"), limited.names())
        assertEquals(true, limited.state.value.moreInPaidVersion)

        val unlimited = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        fail()
        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome"), unlimited.names())
        assertEquals(false, unlimited.state.value.moreInPaidVersion)
    }
}
