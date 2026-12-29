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
    private var requests = 0
    private val source = CitySource { requests++; answer() }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start, and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, requests)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests again and replaces the cities`() {
        val viewModel = WeatherViewModel(source)
        answer = { listOf(City("Rome", 20.0)) }
        viewModel.refresh()
        assertEquals(2, requests)
        assertEquals(WeatherState(listOf(City("Rome", 20.0))), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and the next success clears it`() {
        val viewModel = WeatherViewModel(source)
        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)

        answer = { listOf(paris) }
        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `the failure stays displayed until a request succeeds`() {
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
    fun `a late answer does not replace a newer one`() {
        val slow = CompletableDeferred<List<City>>()
        answer = { slow.await() }
        val viewModel = WeatherViewModel(source)
        answer = { listOf(paris) }
        viewModel.refresh()
        slow.complete(listOf(oslo))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }
}
