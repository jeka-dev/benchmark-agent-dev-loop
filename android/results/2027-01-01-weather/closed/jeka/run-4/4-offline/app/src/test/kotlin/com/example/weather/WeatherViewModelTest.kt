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
    private val lyon = City("Lyon", 15.0)
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = MemoryStore()

    private class MemoryStore(var saved: List<City> = emptyList()) : CityStore {
        var loading = CompletableDeferred(Unit)
        override suspend fun load(): List<City> {
            loading.await()
            return saved
        }
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun requestsTheCitiesAtStart() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, lyon))
        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
    }

    @Test
    fun refreshReplacesTheCities() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
        requests[1].complete(listOf(lyon))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun failureAtStartShowsNoConnection() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun failureKeepsTheCitiesUntilARequestSucceeds() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
        requests[2].complete(listOf(lyon))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun lateAnswerOfAReplacedRequestIsIgnored() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        requests[1].complete(listOf(lyon))
        requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun onlyTheFirstCitiesInAlphabeticalOrderAreShown() {
        assertEquals(WeatherState(cities("A", "B", "C"), moreInPaidVersion = true), shown(3, "D", "C", "B", "A"))
    }

    @Test
    fun paidVersionIsNotProposedWhenAllTheCitiesAreShown() {
        assertEquals(WeatherState(cities("A", "B", "C")), shown(3, "C", "B", "A"))
        assertEquals(WeatherState(cities("A")), shown(3, "A"))
        assertEquals(WeatherState(), shown(3))
    }

    @Test
    fun allTheCitiesAreShownWithoutLimit() {
        assertEquals(WeatherState(cities("A", "B", "C", "D")), shown(Int.MAX_VALUE, "D", "C", "B", "A"))
    }

    @Test
    fun failureKeepsTheProposalOfThePaidVersion() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(cities("A", "B", "C", "D"))
        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(
            WeatherState(cities("A", "B", "C"), noConnection = true, moreInPaidVersion = true),
            viewModel.state.value
        )
    }

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }

    private fun shown(maxCities: Int, vararg names: String): WeatherState {
        val viewModel = WeatherViewModel(source, store, maxCities)
        requests.last().complete(cities(*names))
        return viewModel.state.value
    }

    @Test
    fun lastCitiesReceivedAreShownWithoutConnection() {
        WeatherViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris, lyon))

        // The application is stopped, then opened again
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(lyon, paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun savedCitiesFollowTheLimitOfTheEdition() {
        store.saved = cities("D", "C", "B", "A")
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(
            WeatherState(cities("A", "B", "C"), noConnection = true, moreInPaidVersion = true),
            viewModel.state.value
        )
    }

    @Test
    fun failureKeepsTheSavedCities() {
        store.saved = listOf(paris)
        WeatherViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun savedCitiesNeverOverrideTheAnswer() {
        store.saved = listOf(paris)
        store.loading = CompletableDeferred()
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        store.loading.complete(Unit)
        requests.last().complete(listOf(lyon))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
        assertEquals(listOf(lyon), store.saved)
    }
}
