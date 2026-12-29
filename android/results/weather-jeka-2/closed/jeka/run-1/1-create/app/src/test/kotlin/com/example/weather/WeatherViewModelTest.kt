package com.example.weather

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    private val source = FakeCitySource()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        source.requests.single().complete(listOf(PARIS, OSLO))
        assertEquals(WeatherState(listOf(OSLO, PARIS), noConnection = false), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source)
        source.requests[0].completeExceptionally(IOException())
        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        source.requests[0].complete(listOf(PARIS))

        viewModel.refresh()
        source.requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(PARIS), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertTrue("still shown while requesting", viewModel.state.value.noConnection)
        source.requests[2].complete(listOf(OSLO))
        assertEquals(WeatherState(listOf(OSLO), noConnection = false), viewModel.state.value)
    }

    @Test
    fun `a slow former request does not overwrite the last one`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        source.requests[1].complete(listOf(OSLO))
        source.requests[0].complete(listOf(PARIS))
        assertEquals(WeatherState(listOf(OSLO)), viewModel.state.value)
    }
}
