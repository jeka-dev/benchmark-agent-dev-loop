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

    private val lima = City("Lima", 19.0)
    private val oslo = City("Oslo", -3.6)
    private val paris = City("Paris", 12.4)
    private val rome = City("Rome", 17.0)

    /** The requests received, each to be answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val source = CitiesSource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = object : CitiesStore {
        var kept = emptyList<City>()
        override suspend fun load() = kept
        override suspend fun save(cities: List<City>) {
            kept = cities
        }
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities when it starts`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)

        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `shows the cities in alphabetical order`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        succeed(paris, lima, oslo)

        assertEquals(WeatherState(listOf(lima, oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        succeed(paris, lima)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a request that fails keeps the cities`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        succeed(paris)
        viewModel.refresh()
        fail()

        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        fail()
        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)
        succeed(paris)

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `the free edition shows the first three cities of the list and mentions the others`() {
        val viewModel = WeatherViewModel(source, store, allCities = false)
        succeed(rome, paris, oslo, lima)

        assertEquals(
            WeatherState(listOf(lima, oslo, paris), moreInPaid = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `the free edition mentions no other cities when there are three or fewer`() {
        val viewModel = WeatherViewModel(source, store, allCities = false)
        succeed(paris, oslo, lima)
        assertEquals(WeatherState(listOf(lima, oslo, paris)), viewModel.state.value)

        viewModel.refresh()
        succeed()
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `the free edition stops mentioning other cities once there are none`() {
        val viewModel = WeatherViewModel(source, store, allCities = false)
        succeed(rome, paris, oslo, lima)
        viewModel.refresh()
        succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `a request that fails changes only no connection in the free edition`() {
        val viewModel = WeatherViewModel(source, store, allCities = false)
        succeed(rome, paris, oslo, lima)
        viewModel.refresh()
        fail()

        assertEquals(
            WeatherState(listOf(lima, oslo, paris), moreInPaid = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `the paid edition shows all the cities and mentions no others`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        succeed(rome, paris, oslo, lima)

        assertEquals(WeatherState(listOf(lima, oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `opened without connection, shows the last cities received`() {
        WeatherViewModel(source, store, allCities = true)
        succeed(paris, lima)

        val reopened = WeatherViewModel(source, store, allCities = true)
        fail()

        assertEquals(
            WeatherState(listOf(lima, paris), noConnection = true),
            reopened.state.value,
        )
    }

    @Test
    fun `opened without connection, the free edition still mentions the other cities`() {
        WeatherViewModel(source, store, allCities = false)
        succeed(rome, paris, oslo, lima)

        val reopened = WeatherViewModel(source, store, allCities = false)
        fail()

        assertEquals(
            WeatherState(listOf(lima, oslo, paris), moreInPaid = true, noConnection = true),
            reopened.state.value,
        )
    }

    @Test
    fun `the last cities are shown until the answer replaces them`() {
        store.kept = listOf(oslo)
        val viewModel = WeatherViewModel(source, store, allCities = true)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        succeed(paris)

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
        assertEquals(listOf(paris), store.kept)
    }

    @Test
    fun `a request that fails does not change the cities kept`() {
        WeatherViewModel(source, store, allCities = true)
        succeed(paris)
        WeatherViewModel(source, store, allCities = true)
        fail()

        assertEquals(listOf(paris), store.kept)
    }

    @Test
    fun `an older request does not overwrite a newer one`() {
        val viewModel = WeatherViewModel(source, store, allCities = true)
        viewModel.refresh()
        succeed(paris)
        requests.first().complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
