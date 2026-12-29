package com.example.weather

import java.io.IOException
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
    private val source = FakeCitySource()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `cities are requested at start and sorted`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.requests[0].complete(listOf(paris, oslo))
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `failure of the first request is shown`() {
        val viewModel = WeatherViewModel(source)
        source.requests[0].completeExceptionally(IOException())
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        source.requests[0].complete(listOf(paris))

        viewModel.refresh()
        source.requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
        source.requests[2].complete(listOf(oslo))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `late answer of a former request is ignored`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        source.requests[1].complete(listOf(oslo))
        source.requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
