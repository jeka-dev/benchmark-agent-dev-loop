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

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun requestsTheCitiesAtStart() {
        val viewModel = WeatherViewModel(source)

        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
        requests[0].complete(listOf(paris, oslo))
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun refreshReplacesTheCities() {
        val viewModel = WeatherViewModel(source)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].complete(listOf(oslo))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun failureAtStartShowsNoConnection() {
        val viewModel = WeatherViewModel(source)
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun failureKeepsTheCities() {
        val viewModel = WeatherViewModel(source)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())

        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun noConnectionStaysUntilARequestSucceeds() {
        val viewModel = WeatherViewModel(source)
        requests[0].completeExceptionally(IOException())

        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)
        requests[1].complete(listOf(paris))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun olderAnswerDoesNotReplaceANewerOne() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()

        requests[1].complete(listOf(oslo))
        requests[0].complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
