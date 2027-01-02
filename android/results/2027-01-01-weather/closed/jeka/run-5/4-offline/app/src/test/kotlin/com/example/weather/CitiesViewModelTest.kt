package com.example.weather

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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CitiesViewModelTest {

    private val paris = City("Paris", 12.4)
    private val oslo = City("Oslo", -3.0)

    /** One entry per request, that the test completes when it wants. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    private var saved = emptyList<City>()
    private val store = object : CityStore {
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) { saved = cities }
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        assertEquals(1, requests.size)
        assertEquals(CitiesState(), viewModel.state.value)

        requests[0].complete(listOf(paris, oslo))
        assertEquals(CitiesState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        assertEquals(2, requests.size)
        requests[1].complete(listOf(oslo))
        assertEquals(CitiesState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `failure of the first request is shown`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(CitiesState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and is shown until a request succeeds`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(CitiesState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(CitiesState(listOf(paris), noConnection = true), viewModel.state.value)
        requests[2].complete(listOf(oslo))
        assertEquals(CitiesState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `late answer of a former request is ignored`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        requests[1].complete(listOf(oslo))
        requests[0].complete(listOf(paris))
        assertEquals(CitiesState(listOf(oslo)), viewModel.state.value)
    }
    private val fourCities = listOf("Rome", "Paris", "Oslo", "Berlin").map { City(it, 0.0) }

    private fun CitiesViewModel.names() = state.value.cities.map { it.name }

    @Test
    fun `only the first cities in alphabetical order are kept, and the others are signaled`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(fourCities)
        assertEquals(listOf("Berlin", "Oslo", "Paris"), viewModel.names())
        assertEquals(true, viewModel.state.value.hasMore)
    }

    @Test
    fun `nothing is signaled when there are just as many cities as allowed`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(fourCities.take(3))
        assertEquals(listOf("Oslo", "Paris", "Rome"), viewModel.names())
        assertEquals(false, viewModel.state.value.hasMore)
    }

    @Test
    fun `failure keeps the signal, and the next success updates it`() {
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(fourCities)
        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(true, viewModel.state.value.hasMore)
        viewModel.refresh()
        requests[2].complete(listOf(paris))
        assertEquals(CitiesState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `all the cities are kept without limit`() {
        val viewModel = CitiesViewModel(source, store, maxCities = Int.MAX_VALUE)
        requests[0].complete(fourCities)
        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome"), viewModel.names())
        assertEquals(false, viewModel.state.value.hasMore)
    }

    @Test
    fun `last cities received are shown while the first request runs, and if it fails`() {
        saved = listOf(paris, oslo)
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        assertEquals(CitiesState(listOf(oslo, paris)), viewModel.state.value)

        requests[0].completeExceptionally(IOException())
        assertEquals(CitiesState(listOf(oslo, paris), noConnection = true), viewModel.state.value)
        assertEquals(listOf(paris, oslo), saved)
    }

    @Test
    fun `last cities received follow the limit of the edition`() {
        saved = fourCities
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].completeExceptionally(IOException())
        assertEquals(listOf("Berlin", "Oslo", "Paris"), viewModel.names())
        assertEquals(true, viewModel.state.value.hasMore)
    }

    @Test
    fun `cities received replace the saved ones`() {
        saved = listOf(paris)
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(listOf(oslo))
        assertEquals(CitiesState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), saved)
    }

    @Test
    fun `failed refresh does not bring back the cities of the previous start`() {
        saved = listOf(paris)
        val viewModel = CitiesViewModel(source, store, maxCities = 3)
        requests[0].complete(emptyList())
        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(CitiesState(noConnection = true), viewModel.state.value)
    }
}
