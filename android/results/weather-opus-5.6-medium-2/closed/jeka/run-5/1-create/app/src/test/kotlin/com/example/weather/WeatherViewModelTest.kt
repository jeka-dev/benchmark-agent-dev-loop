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
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source)
        answer = { listOf(paris) }
        viewModel.refresh()
        assertEquals(2, requests)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        answer = { throw IOException() }
        assertEquals(WeatherState(noConnection = true), WeatherViewModel(source).state.value)
    }

    @Test
    fun `a failure keeps the cities, and a success removes the message`() {
        val viewModel = WeatherViewModel(source)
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
        val viewModel = WeatherViewModel(source)
        val pending = CompletableDeferred<List<City>>()
        answer = { pending.await() }
        viewModel.refresh()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)

        pending.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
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
            val viewModel = WeatherViewModel(source)
            answer = { listOf(paris) }
            viewModel.refresh()
            end(slow)
            assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
        }
    }
}
