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

class MemoryCityStore(var saved: List<City> = emptyList()) : CityStore {
    override suspend fun load() = saved
    override suspend fun save(cities: List<City>) { saved = cities }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    private val paris = City("Paris", 12.4, "rain")
    private val berlin = City("Berlin", 8.0, "cloud")

    /** One per request, answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource { CompletableDeferred<List<City>>().also(requests::add).await() }

    private val store = MemoryCityStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `cities are requested at start, and sorted`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, berlin))

        assertEquals(WeatherState(listOf(berlin, paris)), viewModel.state.value)
    }

    @Test
    fun `failure at start shows no connection`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and the message stays until a success`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
        requests[2].complete(listOf(berlin))
        assertEquals(WeatherState(listOf(berlin), noConnection = false), viewModel.state.value)
    }

    private val madrid = City("Madrid", 20.0, "sun")
    private val oslo = City("Oslo", -3.0, "snow")

    @Test
    fun `only the first cities in alphabetical order are shown when there are more than the limit`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris, oslo, madrid, berlin))

        assertEquals(WeatherState(listOf(berlin, madrid, oslo), hasHiddenCities = true), viewModel.state.value)
    }

    @Test
    fun `no city is hidden when there are exactly as many as the limit`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris, madrid, berlin))

        assertEquals(WeatherState(listOf(berlin, madrid, paris), hasHiddenCities = false), viewModel.state.value)
    }

    @Test
    fun `failure keeps the information that cities are hidden, and a success updates it`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 1)
        requests[0].complete(listOf(paris, berlin))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(berlin), hasHiddenCities = true, noConnection = true), viewModel.state.value)

        viewModel.refresh()
        requests[2].complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris), hasHiddenCities = false), viewModel.state.value)
    }

    @Test
    fun `without connection, the last cities received are shown after a restart`() {
        WeatherViewModel(source, store, maxCities = 1)
        requests[0].complete(listOf(paris, berlin))

        val restarted = WeatherViewModel(source, store, maxCities = 1)
        assertEquals(WeatherState(listOf(berlin), hasHiddenCities = true), restarted.state.value)
        requests[1].completeExceptionally(IOException())

        assertEquals(WeatherState(listOf(berlin), hasHiddenCities = true, noConnection = true), restarted.state.value)
    }

    @Test
    fun `the new cities replace the saved ones, even when there are none`() {
        store.saved = listOf(paris)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(emptyList())

        assertEquals(WeatherState(), viewModel.state.value)
        assertEquals(emptyList<City>(), store.saved)
    }

    @Test
    fun `a failure does not change the saved cities`() {
        store.saved = listOf(paris)
        WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())

        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `the answer of a replaced request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        requests[1].complete(listOf(berlin))
        requests[0].complete(listOf(paris))

        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }
}
