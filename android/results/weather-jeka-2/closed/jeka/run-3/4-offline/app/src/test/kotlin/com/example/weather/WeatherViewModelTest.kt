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
    private val store = FakeCityStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `cities are requested at start and sorted`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.requests[0].complete(listOf(paris, oslo))
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `failure of the first request is shown`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        source.requests[0].completeExceptionally(IOException())
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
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
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        source.requests[1].complete(listOf(oslo))
        source.requests[0].complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private fun stateFor(maxCities: Int, vararg names: String): WeatherState {
        val viewModel = WeatherViewModel(source, store, maxCities)
        source.requests.last().complete(names.map { City(it, 10.0) })
        return viewModel.state.value
    }

    @Test
    fun `cities beyond the limit are left out, in alphabetical order`() {
        val state = stateFor(3, "Rome", "Paris", "Oslo", "Berlin")
        assertEquals(listOf("Berlin", "Oslo", "Paris"), state.cities.map { it.name })
        assertEquals(true, state.hasMoreCities)
    }

    @Test
    fun `nothing is left out when the limit is just reached`() {
        val state = stateFor(3, "Rome", "Paris", "Oslo")
        assertEquals(3, state.cities.size)
        assertEquals(false, state.hasMoreCities)
    }

    @Test
    fun `nothing is left out without a limit`() {
        val state = stateFor(Int.MAX_VALUE, "Rome", "Paris", "Oslo", "Berlin")
        assertEquals(4, state.cities.size)
        assertEquals(false, state.hasMoreCities)
    }

    @Test
    fun `failure keeps telling that there are more cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 1)
        source.requests[0].complete(listOf(paris, oslo))
        viewModel.refresh()
        source.requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(oslo), noConnection = true, hasMoreCities = true), viewModel.state.value)
    }

    @Test
    fun `last cities received are shown at start, with the failure if any`() {
        WeatherViewModel(source, store, maxCities = 3)
        source.requests[0].complete(listOf(paris, oslo))

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(oslo, paris)), restarted.state.value)
        source.requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), restarted.state.value)
    }

    @Test
    fun `limit applies to the stored cities, which are all kept`() {
        WeatherViewModel(source, store, maxCities = 1)
        source.requests[0].complete(listOf(paris, oslo))
        assertEquals(listOf(paris, oslo), store.cities)

        val restarted = WeatherViewModel(source, store, maxCities = 1)
        assertEquals(WeatherState(listOf(oslo), hasMoreCities = true), restarted.state.value)
    }

    @Test
    fun `failure keeps the stored cities, and an answer replaces them`() {
        store.cities = listOf(paris)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        source.requests[0].completeExceptionally(IOException())
        assertEquals(listOf(paris), store.cities)

        viewModel.refresh()
        source.requests[1].complete(listOf(oslo))
        assertEquals(listOf(oslo), store.cities)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }
}
