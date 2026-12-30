package com.example.weather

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
    private val berlin = City("Berlin", 7.0)
    private val source = FakeCitiesSource()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.succeed(paris, berlin)

        assertEquals(WeatherState(listOf(berlin, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source)
        source.succeed(paris)

        viewModel.refresh()
        assertEquals(2, source.requests.size)
        source.succeed(berlin)

        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `a failure at start shows no connection`() {
        val viewModel = WeatherViewModel(source)
        source.fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(source)
        source.succeed(paris)

        viewModel.refresh()
        source.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals("until it succeeds", true, viewModel.state.value.noConnection)
        source.succeed(berlin)
        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `the answer of an older request is ignored`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        source.succeed(berlin)

        source.requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }
}
