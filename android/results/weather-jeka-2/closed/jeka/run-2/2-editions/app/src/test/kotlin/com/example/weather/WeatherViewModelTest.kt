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
        assertEquals(WeatherState(listOf(oslo, paris)), WeatherViewModel(repository, Int.MAX_VALUE).state.value)
    }

    @Test
    fun `a failure at start shows no connection`() {
        answer = { throw IOException() }
        assertEquals(WeatherState(emptyList(), noConnection = true), WeatherViewModel(repository, Int.MAX_VALUE).state.value)
    }

    @Test
    fun `a failure keeps the cities, and the next success removes the message`() {
        val viewModel = WeatherViewModel(repository, Int.MAX_VALUE)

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
        val viewModel = WeatherViewModel(repository, Int.MAX_VALUE)

        answer = { listOf(oslo) }
        viewModel.refresh()
        late.complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 0.0) }

    @Test
    fun `above the limit, only the first cities in alphabetical order are shown`() {
        answer = { cities("Rome", "Paris", "Oslo", "Lima") }
        assertEquals(
            WeatherState(cities("Lima", "Oslo", "Paris"), hasMoreCities = true),
            WeatherViewModel(repository, 3).state.value,
        )
    }

    @Test
    fun `at the limit, there are no more cities`() {
        answer = { cities("Lima", "Oslo", "Paris") }
        assertEquals(WeatherState(cities("Lima", "Oslo", "Paris")), WeatherViewModel(repository, 3).state.value)
    }

    @Test
    fun `a failure keeps the information that there are more cities, a success updates it`() {
        answer = { cities("Lima", "Oslo", "Paris", "Rome") }
        val viewModel = WeatherViewModel(repository, 3)

        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(
            WeatherState(cities("Lima", "Oslo", "Paris"), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )

        answer = { cities("Lima") }
        viewModel.refresh()
        assertEquals(WeatherState(cities("Lima")), viewModel.state.value)
    }
}
