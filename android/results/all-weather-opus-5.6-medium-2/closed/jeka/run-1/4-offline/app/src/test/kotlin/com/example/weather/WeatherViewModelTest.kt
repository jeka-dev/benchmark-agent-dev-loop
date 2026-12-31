package com.example.weather

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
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

    private val store = MemoryCityStore()

    // As a blocking HTTP call, it goes to its end even when cancelled.
    private val source = CitySource {
        val answer = CompletableDeferred<List<City>>().also { requests += it }
        withContext(NonCancellable) { answer.await() }
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun fail(request: Int) = requests[request].completeExceptionally(IOException("test"))

    @Test
    fun `requests the cities when it starts`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, oslo))
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(listOf(paris, oslo))
        viewModel.refresh()
        requests[1].complete(listOf(paris.copy(temperature = 15.0)))
        assertEquals(WeatherState(listOf(City("Paris", 15.0))), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and the next success clears it`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(listOf(paris))
        viewModel.refresh()
        fail(1)
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals("until the answer", true, viewModel.state.value.noConnection)
        requests[2].complete(listOf(oslo))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a failure of the first request is shown`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        fail(0)
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a late answer to a former request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        viewModel.refresh()
        requests[1].complete(listOf(oslo))
        requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a late failure of a former request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        viewModel.refresh()
        requests[1].complete(listOf(oslo))
        fail(0)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 1.0) }

    @Test
    fun `a limited edition shows the first cities in alphabetical order, and tells that there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(cities("Rome", "Paris", "Oslo", "Berlin"))
        assertEquals(WeatherState(cities("Berlin", "Oslo", "Paris"), moreCities = true), viewModel.state.value)

        viewModel.refresh()
        fail(1)
        assertEquals(
            WeatherState(cities("Berlin", "Oslo", "Paris"), moreCities = true, noConnection = true),
            viewModel.state.value,
        )

        viewModel.refresh()
        requests[2].complete(cities("Rome", "Paris", "Oslo"))
        assertEquals(WeatherState(cities("Oslo", "Paris", "Rome")), viewModel.state.value)
    }

    @Test
    fun `an unlimited edition shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(cities("Rome", "Paris", "Oslo", "Berlin"))
        assertEquals(WeatherState(cities("Berlin", "Oslo", "Paris", "Rome")), viewModel.state.value)
    }

    @Test
    fun `shows the last cities received when it starts, and still does without connection`() {
        WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(cities("Rome", "Paris", "Oslo", "Berlin"))

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        val expected = WeatherState(cities("Berlin", "Oslo", "Paris"), moreCities = true)
        assertEquals("before the answer", expected, restarted.state.value)
        fail(1)
        assertEquals(expected.copy(noConnection = true), restarted.state.value)

        restarted.refresh()
        requests[2].complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), restarted.state.value)
        assertEquals(listOf(paris), store.cities)
    }

    @Test
    fun `a failure or an ignored answer does not change the stored cities`() {
        store.cities = listOf(oslo)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        fail(1)
        requests[0].complete(listOf(paris))
        assertEquals(listOf(oslo), store.cities)
        assertEquals(WeatherState(listOf(oslo), noConnection = true), viewModel.state.value)
    }
}
