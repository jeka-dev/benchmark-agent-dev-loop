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

    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val store = MemoryCityStore()
    private val api = WeatherApi { CompletableDeferred<List<City>>().also { requests += it }.await() }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start and sorts them`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, oslo))
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        assertEquals(2, requests.size)
        requests[1].complete(listOf(oslo))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
        requests[2].complete(listOf(oslo))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a failure at start is shown`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a former request does not overwrite the last one`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        viewModel.refresh()
        requests[1].complete(listOf(oslo))
        requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 1.0) }

    private fun stateFor(maxCities: Int, cities: List<City>): WeatherState {
        val viewModel = WeatherViewModel(api, store, maxCities)
        requests.last().complete(cities)
        return viewModel.state.value
    }

    @Test
    fun `with a limit, only the first cities in alphabetical order are shown`() {
        assertEquals(
            WeatherState(cities("Berlin", "Oslo", "Paris"), hasMoreCities = true),
            stateFor(3, cities("Rome", "Paris", "Oslo", "Berlin")),
        )
    }

    @Test
    fun `as many cities as the limit are all shown, and there are no more`() {
        assertEquals(WeatherState(cities("Oslo", "Paris", "Rome")), stateFor(3, cities("Rome", "Paris", "Oslo")))
    }

    @Test
    fun `without limit, all the cities are shown`() {
        val many = (100..199).map { City("City $it", 1.0) }
        assertEquals(WeatherState(many), stateFor(Int.MAX_VALUE, many))
    }

    @Test
    fun `a failure keeps the hint about more cities, and a success updates it`() {
        val viewModel = WeatherViewModel(api, store, maxCities = 1)
        requests[0].complete(listOf(paris, oslo))
        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(oslo), hasMoreCities = true, noConnection = true), viewModel.state.value)

        viewModel.refresh()
        requests[2].complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `after a restart without connection, the last cities received are shown`() {
        WeatherViewModel(api, store, maxCities = 1)
        requests[0].complete(listOf(paris, oslo))

        val restarted = WeatherViewModel(api, store, maxCities = 1)
        assertEquals(WeatherState(listOf(oslo), hasMoreCities = true), restarted.state.value)
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(oslo), hasMoreCities = true, noConnection = true), restarted.state.value)
    }

    @Test
    fun `after a restart, the cities received replace the saved ones`() {
        store.cities = listOf(paris)
        val viewModel = WeatherViewModel(api, store, maxCities = 3)
        requests[0].complete(listOf(oslo))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), store.cities)
    }

    @Test
    fun `a failure keeps the saved cities`() {
        store.cities = listOf(paris)
        WeatherViewModel(api, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(listOf(paris), store.cities)
    }

    @Test
    fun `a refresh during the loading of the saved cities does not lose them`() {
        val loadings = mutableListOf<CompletableDeferred<List<City>>>()
        val slowStore = object : CityStore {
            override suspend fun load() = CompletableDeferred<List<City>>().also { loadings += it }.await()
            override suspend fun save(cities: List<City>) = Unit
        }
        val viewModel = WeatherViewModel(api, slowStore, maxCities = 3)
        viewModel.refresh()
        loadings.last().complete(listOf(paris))
        requests.last().completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }
}
