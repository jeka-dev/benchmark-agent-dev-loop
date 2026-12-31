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

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, athens))

        assertEquals(WeatherState(listOf(athens, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        assertEquals(2, requests.size)
        requests[1].complete(listOf(athens))

        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }

    @Test
    fun `first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source)
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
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
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        requests[1].complete(listOf(athens))
        requests[0].complete(listOf(paris))

        assertEquals(WeatherState(listOf(athens)), viewModel.state.value)
    }
}
