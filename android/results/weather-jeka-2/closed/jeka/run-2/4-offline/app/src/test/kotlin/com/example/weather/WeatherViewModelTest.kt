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
    private var answer: suspend () -> List<City> = { listOf(paris, oslo) }
    private val repository = CityRepository { answer() }

    private class MemoryStore(var saved: List<City> = emptyList()) : CityStore {
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    private val store = MemoryStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start, and sorts them`() {
        assertEquals(WeatherState(listOf(oslo, paris)), WeatherViewModel(repository, store, Int.MAX_VALUE).state.value)
    }

    @Test
    fun `a failure at start shows no connection`() {
        answer = { throw IOException() }
        assertEquals(WeatherState(emptyList(), noConnection = true), WeatherViewModel(repository, store, Int.MAX_VALUE).state.value)
    }

    @Test
    fun `a failure keeps the cities, and the next success removes the message`() {
        val viewModel = WeatherViewModel(repository, store, Int.MAX_VALUE)

        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)

        val pending = CompletableDeferred<List<City>>()
        answer = { pending.await() }
        viewModel.refresh()
        assertEquals("until the answer", true, viewModel.state.value.noConnection)

        pending.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a late answer does not replace the one of a newer request`() {
        val late = CompletableDeferred<List<City>>()
        answer = { late.await() }
        val viewModel = WeatherViewModel(repository, store, Int.MAX_VALUE)

        answer = { listOf(oslo) }
        viewModel.refresh()
        late.complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 0.0) }

    @Test
    fun `above the limit, only the first cities in alphabetical order are shown`() {
        answer = { cities("Rome", "Paris", "Oslo", "Lima") }
        assertEquals(
            WeatherState(cities("Lima", "Oslo", "Paris"), hasMoreCities = true),
            WeatherViewModel(repository, store, 3).state.value,
        )
    }

    @Test
    fun `at the limit, there are no more cities`() {
        answer = { cities("Lima", "Oslo", "Paris") }
        assertEquals(WeatherState(cities("Lima", "Oslo", "Paris")), WeatherViewModel(repository, store, 3).state.value)
    }

    @Test
    fun `a failure keeps the information that there are more cities, a success updates it`() {
        answer = { cities("Lima", "Oslo", "Paris", "Rome") }
        val viewModel = WeatherViewModel(repository, store, 3)

        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(
            WeatherState(cities("Lima", "Oslo", "Paris"), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )

        answer = { cities("Lima") }
        viewModel.refresh()
        assertEquals(WeatherState(cities("Lima")), viewModel.state.value)
    }

    @Test
    fun `without connection, the last cities received are shown at start`() {
        WeatherViewModel(repository, store, 3)

        answer = { throw IOException() }
        assertEquals(
            WeatherState(listOf(oslo, paris), noConnection = true),
            WeatherViewModel(repository, store, 3).state.value,
        )
    }

    @Test
    fun `the last cities received are shown while the first request runs, then replaced`() {
        store.saved = listOf(paris)
        val pending = CompletableDeferred<List<City>>()
        answer = { pending.await() }
        val viewModel = WeatherViewModel(repository, store, 3)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)

        pending.complete(listOf(oslo))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), store.saved)
    }

    @Test
    fun `a failure does not erase the saved cities`() {
        store.saved = listOf(paris)
        answer = { throw IOException() }
        WeatherViewModel(repository, store, 3).refresh()
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `the limit of the edition applies to the saved cities`() {
        answer = { cities("Rome", "Paris", "Oslo", "Lima") }
        WeatherViewModel(repository, store, 3)

        answer = { throw IOException() }
        assertEquals(
            WeatherState(cities("Lima", "Oslo", "Paris"), noConnection = true, hasMoreCities = true),
            WeatherViewModel(repository, store, 3).state.value,
        )
    }
}
