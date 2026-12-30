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

    private var requests = 0
    private var answer: suspend () -> List<City> = { listOf(paris, oslo) }
    private val store = MemoryCityStore()
    private val source = CitySource {
        requests++
        answer()
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, requests)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        answer = { listOf(paris) }
        viewModel.refresh()
        assertEquals(2, requests)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        answer = { throw IOException() }
        assertEquals(WeatherState(noConnection = true), WeatherViewModel(source, store, maxCities = 3).state.value)
    }

    @Test
    fun `a failure keeps the cities, and a success removes the message`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)

        answer = { listOf(paris) }
        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `the message stays until the new request succeeds`() {
        answer = { throw IOException() }
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        val pending = CompletableDeferred<List<City>>()
        answer = { pending.await() }
        viewModel.refresh()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)

        pending.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    private val fourCities = listOf("Rome", "Paris", "Oslo", "Athens").map { City(it, 10.0) }

    private fun WeatherViewModel.names() = state.value.cities.map { it.name }

    @Test
    fun `only the first cities in alphabetical order are shown, when there are more`() {
        answer = { fourCities }
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(listOf("Athens", "Oslo", "Paris"), viewModel.names())
        assertEquals(true, viewModel.state.value.hasMoreCities)
    }

    @Test
    fun `exactly as many cities as the limit are all shown`() {
        answer = { fourCities.take(3) }
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(listOf("Oslo", "Paris", "Rome"), viewModel.names())
        assertEquals(false, viewModel.state.value.hasMoreCities)
    }

    @Test
    fun `without limit, all the cities are shown`() {
        answer = { fourCities }
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        assertEquals(listOf("Athens", "Oslo", "Paris", "Rome"), viewModel.names())
        assertEquals(false, viewModel.state.value.hasMoreCities)
    }

    @Test
    fun `a failure keeps what is known of the other cities`() {
        answer = { fourCities }
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        val before = viewModel.state.value
        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(before.copy(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `started again without connection, it shows the last cities received`() {
        answer = { fourCities }
        val before = WeatherViewModel(source, store, maxCities = 3).state.value
        answer = { throw IOException() }
        val after = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(before.copy(noConnection = true), after.state.value)
        assertEquals(true, after.state.value.hasMoreCities)
    }

    @Test
    fun `the last cities received are shown while the first request is in progress`() {
        store.saved = listOf(paris, oslo)
        val pending = CompletableDeferred<List<City>>()
        answer = { pending.await() }
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        pending.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a failure does not change the cities kept`() {
        store.saved = listOf(paris)
        answer = { throw IOException() }
        WeatherViewModel(source, store, maxCities = 3).refresh()
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `a replaced request has no effect, whether it succeeds or fails`() {
        for (end in listOf<(CompletableDeferred<List<City>>) -> Unit>(
            { it.complete(listOf(oslo)) },
            { it.completeExceptionally(IOException()) },
        )) {
            val slow = CompletableDeferred<List<City>>()
            // As a blocking HTTP call, it goes on after its cancellation.
            answer = { withContext(NonCancellable) { slow.await() } }
            store.saved = emptyList()
            val viewModel = WeatherViewModel(source, store, maxCities = 3)
            answer = { listOf(paris) }
            viewModel.refresh()
            end(slow)
            assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
            assertEquals(listOf(paris), store.saved)
        }
    }
}
