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
    private val store = object : CityStore {
        var saved = emptyList<City>()
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start, and sorts them`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        assertEquals(1, api.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        api.succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `a failure at start shows no connection`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and the message stays until a success`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(paris)

        viewModel.refresh()
        api.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        api.succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a late answer doesn't overwrite a newer one`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        viewModel.refresh()
        api.succeed(paris)

        api.requests.first().complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 0.0) }

    @Test
    fun `beyond the maximum, keeps the first cities in alphabetical order`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(*cities("Rome", "Paris", "Bern", "Oslo").toTypedArray())

        assertEquals(WeatherState(cities("Bern", "Oslo", "Paris"), moreCities = true), viewModel.state.value)

        viewModel.refresh()
        api.fail()
        assertEquals(
            WeatherState(cities("Bern", "Oslo", "Paris"), moreCities = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `up to the maximum, no city is left out`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(*cities("Bern", "Oslo", "Paris", "Rome").toTypedArray())

        viewModel.refresh()
        api.succeed(*cities("Bern", "Oslo", "Paris").toTypedArray())

        assertEquals(WeatherState(cities("Bern", "Oslo", "Paris")), viewModel.state.value)
    }

    @Test
    fun `without maximum, keeps all the cities`() {
        val viewModel = WeatherViewModel(api, store, maxCities = Int.MAX_VALUE)
        val names = Array(50) { "City %02d".format(it) }
        api.succeed(*cities(*names).toTypedArray())

        assertEquals(WeatherState(cities(*names)), viewModel.state.value)
    }

    @Test
    fun `the last cities received are shown at start, with no connection when the request fails`() {
        store.saved = listOf(paris, oslo)
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        api.fail()

        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)
        assertEquals(listOf(paris, oslo), store.saved)
    }

    @Test
    fun `a success replaces the cities of the last time`() {
        store.saved = listOf(paris)
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.succeed(oslo)

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), store.saved)
    }

    @Test
    fun `the cities left out are remembered as well`() {
        store.saved = cities("Rome", "Paris", "Bern", "Oslo")
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        api.fail()

        assertEquals(
            WeatherState(cities("Bern", "Oslo", "Paris"), moreCities = true, noConnection = true),
            viewModel.state.value,
        )
    }
}
