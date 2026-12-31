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

    private val paris = City("Paris", 12.4, "rain")
    private val athens = City("Athens", 25.0, "sun")

    /** One entry per request, completed by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = WeatherSource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    private val store = MemoryCityStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, athens))

        assertEquals(WeatherState(listOf(athens, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        assertEquals(2, requests.size)
        requests[1].complete(listOf(athens))

        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }

    @Test
    fun `first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        requests[2].complete(listOf(athens))
        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }

    @Test
    fun `answer of a replaced request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        requests[1].complete(listOf(athens))
        requests[0].complete(listOf(paris))

        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }

    private fun stateFor(maxCities: Int, cities: List<City>): WeatherState {
        val viewModel = WeatherViewModel(source, store, maxCities)
        requests.last().complete(cities)
        return viewModel.state.value
    }

    @Test
    fun `limited edition shows the first cities in alphabetical order, and tells there are more`() {
        assertEquals(
            WeatherState(cities("Athens", "Bern", "Oslo"), moreInPaidVersion = true),
            stateFor(3, cities("Paris", "Oslo", "Bern", "Athens")),
        )
    }

    @Test
    fun `limited edition doesn't mention the paid version when all the cities are shown`() {
        assertEquals(WeatherState(cities("Bern", "Oslo", "Paris")), stateFor(3, cities("Paris", "Oslo", "Bern")))
        assertEquals(WeatherState(), stateFor(3, emptyList()))
    }

    @Test
    fun `unlimited edition shows all the cities, and never mentions the paid version`() {
        val many = (100..299).map { City("City $it", 10.0) }

        assertEquals(WeatherState(many), stateFor(Int.MAX_VALUE, many.reversed()))
    }

    @Test
    fun `failure keeps the mention of the paid version`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 1)
        requests[0].complete(cities("Oslo", "Bern"))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())

        assertEquals(
            WeatherState(cities("Bern"), moreInPaidVersion = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `last cities received are shown when it starts, then with no connection`() {
        WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(cities("Paris", "Oslo", "Bern", "Athens"))

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        val shown = WeatherState(cities("Athens", "Bern", "Oslo"), moreInPaidVersion = true)
        assertEquals(shown, restarted.state.value)

        requests[1].completeExceptionally(IOException())
        assertEquals(shown.copy(noConnection = true), restarted.state.value)
    }

    @Test
    fun `failure doesn't erase the saved cities, and an answer replaces them`() {
        store.saved = listOf(paris)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(listOf(paris), store.saved)

        viewModel.refresh()
        requests[1].complete(listOf(athens))
        assertEquals(listOf(athens), store.saved)
        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }

    @Test
    fun `refresh before the saved cities are loaded shows them, then the answer`() {
        val loaded = CompletableDeferred<List<City>>()
        val slowStore = object : CityStore {
            override suspend fun load() = loaded.await()
            override suspend fun save(cities: List<City>) = Unit
        }
        val viewModel = WeatherViewModel(source, slowStore, maxCities = 3)
        viewModel.refresh()

        loaded.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)

        requests.last().complete(listOf(athens))
        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }
}
