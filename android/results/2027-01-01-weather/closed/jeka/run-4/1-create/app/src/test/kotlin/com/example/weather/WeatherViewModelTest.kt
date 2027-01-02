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

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun requestsTheCitiesAtStart() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, lyon))
        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
    }

    @Test
    fun refreshReplacesTheCities() {
        val viewModel = WeatherViewModel(source)
        requests[0].complete(listOf(paris))

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
        requests[1].complete(listOf(lyon))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun failureAtStartShowsNoConnection() {
        val viewModel = WeatherViewModel(source)
        requests[0].completeExceptionally(IOException())
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun failureKeepsTheCitiesUntilARequestSucceeds() {
        val viewModel = WeatherViewModel(source)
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
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        requests[1].complete(listOf(lyon))
        requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }
}
