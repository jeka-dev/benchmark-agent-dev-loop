package com.example.weather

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

    private val api = FakeWeatherApi()
    private val store = FakeCityStore()
    private lateinit var viewModel: WeatherViewModel

    @Before
    fun start() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
    }

    @After
    fun stop() = Dispatchers.resetMain()

    private fun assertState(vararg cities: City, noConnection: Boolean) =
        assertEquals(WeatherState(cities.toList(), moreCities = false, noConnection), viewModel.state.value)

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        assertEquals(1, api.requests.size)
        assertState(noConnection = false)
        api.succeed(paris, oslo)
        assertState(oslo, paris, noConnection = false)
    }

    @Test
    fun `refresh replaces the cities`() {
        api.succeed(paris)
        viewModel.refresh()
        assertEquals(2, api.requests.size)
        api.succeed(oslo)
        assertState(oslo, noConnection = false)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        api.fail()
        assertState(noConnection = true)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        api.succeed(paris)
        viewModel.refresh()
        api.fail()
        assertState(paris, noConnection = true)

        viewModel.refresh()
        assertState(paris, noConnection = true)
        api.succeed(oslo)
        assertState(oslo, noConnection = false)
    }

    private val a = City("A", 1.0)
    private val b = City("B", 2.0)
    private val c = City("C", 3.0)
    private val d = City("D", 4.0)

    @Test
    fun `a limited edition shows the first cities in alphabetical order, and tells there are more`() {
        viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(d, c, b, a)
        assertEquals(WeatherState(listOf(a, b, c), moreCities = true), viewModel.state.value)
    }

    @Test
    fun `a limited edition doesn't tell there are more cities when it shows all of them`() {
        viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(c, b, a)
        assertEquals(WeatherState(listOf(a, b, c), moreCities = false), viewModel.state.value)
    }

    @Test
    fun `a failure keeps telling there are more cities, a success updates it`() {
        viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(a, b, c, d)
        viewModel.refresh()
        api.fail()
        assertEquals(WeatherState(listOf(a, b, c), moreCities = true, noConnection = true), viewModel.state.value)
        viewModel.refresh()
        api.succeed(a)
        assertEquals(WeatherState(listOf(a)), viewModel.state.value)
    }

    @Test
    fun `an unlimited edition shows all the cities`() {
        api.succeed(d, c, b, a)
        assertState(a, b, c, d, noConnection = false)
    }

    /** As after the application was stopped: only the store remains. */
    private fun restart(maxCities: Int = Int.MAX_VALUE) {
        viewModel = WeatherViewModel(api, store, maxCities)
    }

    @Test
    fun `without connection, a restart shows the last cities received`() {
        api.succeed(paris)
        viewModel.refresh()
        api.succeed(paris, oslo)
        restart()
        api.fail()
        assertState(oslo, paris, noConnection = true)
    }

    @Test
    fun `a restart shows the last cities while it requests them, then the new ones`() {
        api.succeed(paris)
        restart()
        assertState(paris, noConnection = false)
        api.succeed(oslo)
        assertState(oslo, noConnection = false)
    }

    @Test
    fun `a failure doesn't erase the last cities received`() {
        api.succeed(paris)
        repeat(2) {
            restart()
            api.fail()
        }
        assertState(paris, noConnection = true)
    }

    @Test
    fun `without connection, a limited edition still tells there are more cities`() {
        restart(maxCities = 3)
        api.succeed(d, c, b, a)
        restart(maxCities = 3)
        api.fail()
        assertEquals(WeatherState(listOf(a, b, c), moreCities = true, noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a former request can't overwrite the last one`() {
        viewModel.refresh()
        api.succeed(oslo)
        api.requests.first().complete(listOf(paris))
        assertState(oslo, noConnection = false)
    }
}
