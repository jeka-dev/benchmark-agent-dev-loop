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

    /** The requests received, each one to be answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val service = CityService {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = object : CityStore {
        var saved = emptyList<City>()
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities at start and sorts them`() {
        val viewModel = WeatherViewModel(service, store, Edition.PAID)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val viewModel = WeatherViewModel(service, store, Edition.PAID)
        succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(paris.copy(temperature = 15.0))

        assertEquals(WeatherState(listOf(City("Paris", 15.0))), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = WeatherViewModel(service, store, Edition.PAID)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and no connection stays until a success`() {
        val viewModel = WeatherViewModel(service, store, Edition.PAID)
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
    fun `a late answer to a former request is ignored`() {
        val viewModel = WeatherViewModel(service, store, Edition.PAID)
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `free edition shows the first three cities in alphabetical order, and the paid version`() {
        val viewModel = WeatherViewModel(service, store, Edition.FREE)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(City("Zurich", 1.0), paris, City("Amiens", 2.0), oslo)

        assertEquals(
            WeatherState(listOf(City("Amiens", 2.0), oslo, paris), getPaidVersion = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `free edition keeps the cities and the paid version when a request fails`() {
        val viewModel = WeatherViewModel(service, store, Edition.FREE)
        succeed(City("Zurich", 1.0), paris, City("Amiens", 2.0), oslo)
        val before = viewModel.state.value

        viewModel.refresh()
        fail()

        assertEquals(before.copy(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `free edition stops showing the paid version once there are three cities`() {
        val viewModel = WeatherViewModel(service, store, Edition.FREE)
        succeed(City("Zurich", 1.0), paris, City("Amiens", 2.0), oslo)

        viewModel.refresh()
        succeed(City("Zurich", 1.0), paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris, City("Zurich", 1.0))), viewModel.state.value)
    }

    @Test
    fun `paid edition shows all the cities, and never the paid version`() {
        val viewModel = WeatherViewModel(service, store, Edition.PAID)

        succeed(City("Zurich", 1.0), paris, City("Amiens", 2.0), oslo)

        assertEquals(
            WeatherState(listOf(City("Amiens", 2.0), oslo, paris, City("Zurich", 1.0))),
            viewModel.state.value,
        )
    }

    @Test
    fun `without connection at start, shows the last cities received`() {
        WeatherViewModel(service, store, Edition.PAID)
        succeed(paris, oslo)

        val restarted = WeatherViewModel(service, store, Edition.PAID)
        fail()

        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), restarted.state.value)
    }

    @Test
    fun `at start, the last cities are shown until the new ones are received`() {
        store.saved = listOf(paris)

        val viewModel = WeatherViewModel(service, store, Edition.PAID)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)

        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), store.saved)
    }

    @Test
    fun `a failure keeps the cities saved`() {
        store.saved = listOf(paris)

        WeatherViewModel(service, store, Edition.PAID)
        fail()

        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `free edition without connection at start shows three of the last cities, and the paid version`() {
        store.saved = listOf(City("Zurich", 1.0), paris, City("Amiens", null), oslo)

        val viewModel = WeatherViewModel(service, store, Edition.FREE)
        fail()

        assertEquals(
            WeatherState(listOf(City("Amiens", null), oslo, paris), noConnection = true, getPaidVersion = true),
            viewModel.state.value,
        )
    }
}
