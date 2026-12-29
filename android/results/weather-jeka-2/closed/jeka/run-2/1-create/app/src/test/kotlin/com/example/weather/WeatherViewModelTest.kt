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
    private val repository = CityRepository { answer() }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start, and sorts them`() {
        assertEquals(WeatherState(listOf(oslo, paris)), WeatherViewModel(repository).state.value)
    }

    @Test
    fun `a failure at start shows no connection`() {
        answer = { throw IOException() }
        assertEquals(WeatherState(emptyList(), noConnection = true), WeatherViewModel(repository).state.value)
    }

    @Test
    fun `a failure keeps the cities, and the next success removes the message`() {
        val viewModel = WeatherViewModel(repository)

        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)

        val pending = CompletableDeferred<List<City>>()
        answer = { pending.await() }
        viewModel.refresh()
        assertEquals("until the answer", true, viewModel.state.value.noConnection)

        pending.complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a late answer does not replace the one of a newer request`() {
        val late = CompletableDeferred<List<City>>()
        answer = { late.await() }
        val viewModel = WeatherViewModel(repository)

        answer = { listOf(oslo) }
        viewModel.refresh()
        late.complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
