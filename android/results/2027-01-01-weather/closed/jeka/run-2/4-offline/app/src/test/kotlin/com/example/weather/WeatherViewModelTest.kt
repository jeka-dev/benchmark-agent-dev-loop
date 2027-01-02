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
    private val oslo = City("Oslo", -3.0, "snow")

    /** One per request, completed by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = MemoryCityStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun requestsTheCitiesAtStart() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)

        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
        requests[0].complete(listOf(paris, oslo))
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun refreshReplacesTheCities() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].complete(listOf(oslo))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun failureAtStartShowsNoConnection() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun failureKeepsTheCities() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())

        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun noConnectionStaysUntilARequestSucceeds() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].completeExceptionally(IOException())

        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)
        requests[1].complete(listOf(paris))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun olderAnswerDoesNotReplaceANewerOne() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        viewModel.refresh()

        requests[1].complete(listOf(oslo))
        requests[0].complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }

    private fun stateFor(maxCities: Int, answer: List<City>): WeatherState {
        val viewModel = WeatherViewModel(source, store, maxCities)
        requests.last().complete(answer)
        return viewModel.state.value
    }

    @Test
    fun limitKeepsTheFirstCitiesInAlphabeticalOrder() {
        assertEquals(
            WeatherState(cities("Berlin", "Lima", "Oslo"), hasMoreCities = true),
            stateFor(3, cities("Paris", "Oslo", "Lima", "Berlin")),
        )
    }

    @Test
    fun noMoreCitiesUpToTheLimit() {
        assertEquals(
            WeatherState(cities("Lima", "Oslo", "Paris")),
            stateFor(3, cities("Paris", "Oslo", "Lima")),
        )
        assertEquals(WeatherState(cities("Paris")), stateFor(3, cities("Paris")))
        assertEquals(WeatherState(), stateFor(3, emptyList()))
    }

    @Test
    fun failureKeepsTheLimitedCities() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(cities("A", "B", "C", "D"))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())

        assertEquals(
            WeatherState(cities("A", "B", "C"), hasMoreCities = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun refreshUpdatesWhetherThereAreMoreCities() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(cities("A", "B", "C", "D"))

        viewModel.refresh()
        requests[1].complete(cities("A", "B", "C"))

        assertEquals(WeatherState(cities("A", "B", "C")), viewModel.state.value)
    }

    @Test
    fun storedCitiesAreShownUntilTheAnswer() {
        store.cities = listOf(paris, oslo)
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun lastCitiesReceivedAreShownWithoutConnectionAtTheNextStart() {
        WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(listOf(paris, oslo))

        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[1].completeExceptionally(IOException())

        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun failureKeepsTheStoredCities() {
        store.cities = listOf(paris)
        WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].completeExceptionally(IOException())

        assertEquals(listOf(paris), store.cities)
    }

    @Test
    fun limitAppliesToTheStoredCities() {
        store.cities = cities("D", "C", "B", "A")
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())

        assertEquals(
            WeatherState(cities("A", "B", "C"), hasMoreCities = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun slowStoreDoesNotReplaceTheAnswer() {
        val stored = CompletableDeferred<List<City>>()
        val slowStore = object : CityStore {
            override suspend fun load() = stored.await()
            override suspend fun save(cities: List<City>) = Unit
        }
        val viewModel = WeatherViewModel({ listOf(oslo) }, slowStore, maxCities = Int.MAX_VALUE)
        stored.complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
