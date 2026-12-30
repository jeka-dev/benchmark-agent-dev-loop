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

    private val berlin = City("Berlin", 7.0)
    private val oslo = City("Oslo", -3.0)
    private val paris = City("Paris", 12.4)
    private val zurich = City("Zurich", 5.0)

    /** The requests received so far, answered by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource { CompletableDeferred<List<City>>().also { requests += it }.await() }

    private var saved: List<City>? = null
    private val store = object : CitiesStore {
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = viewModel()
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests[0].complete(listOf(paris, oslo))

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = viewModel()
        requests[0].complete(listOf(paris, oslo))

        viewModel.refresh()
        requests[1].complete(listOf(paris))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a failure of the first request shows no connection`() {
        val viewModel = viewModel()
        requests[0].completeExceptionally(IOException())

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        val viewModel = viewModel()
        requests[0].complete(listOf(oslo))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())
        assertEquals(WeatherState(listOf(oslo), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(oslo), noConnection = true), viewModel.state.value)

        requests[2].complete(listOf(paris))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `an older request does not overwrite the last one`() {
        val viewModel = viewModel()
        viewModel.refresh()
        requests[1].complete(listOf(paris))
        requests[0].complete(listOf(oslo))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `shows the first cities in alphabetical order, and tells when there are more`() {
        val viewModel = viewModel(maxCities = 3)
        requests[0].complete(listOf(paris, zurich, oslo, berlin))

        assertEquals(WeatherState(listOf(berlin, oslo, paris), hasMoreCities = true), viewModel.state.value)
    }

    @Test
    fun `does not tell there are more cities when all of them are shown`() {
        val viewModel = viewModel(maxCities = 3)
        requests[0].complete(listOf(paris, oslo, berlin))
        assertEquals(WeatherState(listOf(berlin, oslo, paris)), viewModel.state.value)

        viewModel.refresh()
        requests[1].complete(emptyList())
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `a refresh updates whether there are more cities`() {
        val viewModel = viewModel(maxCities = 3)
        requests[0].complete(listOf(paris, zurich, oslo, berlin))

        viewModel.refresh()
        requests[1].complete(listOf(paris))

        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `a failure keeps telling that there are more cities`() {
        val viewModel = viewModel(maxCities = 3)
        requests[0].complete(listOf(paris, zurich, oslo, berlin))

        viewModel.refresh()
        requests[1].completeExceptionally(IOException())

        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), hasMoreCities = true, noConnection = true),
            viewModel.state.value
        )
    }

    @Test
    fun `shows the last cities received when it starts, then the new ones`() {
        saved = listOf(paris, oslo)
        val viewModel = viewModel()
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        requests[0].complete(listOf(berlin))
        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `starting without connection shows the last cities received`() {
        viewModel()
        requests[0].complete(listOf(paris, oslo))

        val restarted = viewModel()
        requests[1].completeExceptionally(IOException())

        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), restarted.state.value)
    }

    @Test
    fun `starting without connection still tells that there are more cities`() {
        viewModel(maxCities = 3)
        requests[0].complete(listOf(paris, zurich, oslo, berlin))

        val restarted = viewModel(maxCities = 3)
        requests[1].completeExceptionally(IOException())

        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), hasMoreCities = true, noConnection = true),
            restarted.state.value
        )
    }

    @Test
    fun `a failure does not lose the cities saved`() {
        saved = listOf(paris)
        viewModel()
        requests[0].completeExceptionally(IOException())

        assertEquals(listOf(paris), saved)
    }

    private fun viewModel(maxCities: Int = Int.MAX_VALUE) = WeatherViewModel(source, store, maxCities)
}
