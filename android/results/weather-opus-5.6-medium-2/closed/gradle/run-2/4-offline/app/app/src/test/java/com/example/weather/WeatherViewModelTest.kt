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

    /** One entry for each request made, answered by the test. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()

    private val store = FakeCityStore()

    private val paris = City("Paris", 12.4)
    private val berlin = City("Berlin", 8.0)
    private val madrid = City("Madrid", 21.0)
    private val rome = City("Rome", 18.5)

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun viewModel(cityLimit: Int = Int.MAX_VALUE) = WeatherViewModel(cityLimit, store) {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities when it starts`() {
        val viewModel = viewModel()
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `shows the cities in alphabetical order`() {
        val viewModel = viewModel()
        succeed(paris, berlin)
        assertEquals(WeatherState(listOf(berlin, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = viewModel()
        succeed(paris)
        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(berlin)
        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `first request failing shows no connection`() {
        val viewModel = viewModel()
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities on screen`() {
        val viewModel = viewModel()
        succeed(paris)
        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val viewModel = viewModel()
        fail()
        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `answer to an older request is ignored`() {
        val viewModel = viewModel()
        viewModel.refresh()
        succeed(paris)
        requests.first().complete(listOf(berlin))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `limit keeps the first cities in alphabetical order, and tells there are more`() {
        val viewModel = viewModel(cityLimit = 3)
        succeed(rome, paris, madrid, berlin)
        assertEquals(
            WeatherState(listOf(berlin, madrid, paris), moreInPaidVersion = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `as many cities as the limit are all shown, and there are no more`() {
        val viewModel = viewModel(cityLimit = 3)
        succeed(paris, madrid, berlin)
        assertEquals(WeatherState(listOf(berlin, madrid, paris)), viewModel.state.value)
    }

    @Test
    fun `failure keeps telling there are more cities`() {
        val viewModel = viewModel(cityLimit = 3)
        succeed(rome, paris, madrid, berlin)
        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(listOf(berlin, madrid, paris), moreInPaidVersion = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `there are no more cities once the list is short enough`() {
        val viewModel = viewModel(cityLimit = 3)
        succeed(rome, paris, madrid, berlin)
        viewModel.refresh()
        succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `saved cities are shown before the server answers`() {
        store.saved = listOf(paris, berlin)
        assertEquals(WeatherState(listOf(berlin, paris)), viewModel().state.value)
    }

    @Test
    fun `without connection, a new start shows the last cities received`() {
        viewModel()
        succeed(paris, berlin)

        val restarted = viewModel()
        fail()
        assertEquals(WeatherState(listOf(berlin, paris), noConnection = true), restarted.state.value)
    }

    @Test
    fun `answer replaces the saved cities, even when it is empty`() {
        store.saved = listOf(paris)
        val viewModel = viewModel()
        succeed()
        assertEquals(WeatherState(), viewModel.state.value)
        assertEquals(emptyList<City>(), store.saved)
    }

    @Test
    fun `failure keeps the saved cities`() {
        store.saved = listOf(paris)
        viewModel()
        fail()
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `limit applies to the saved cities`() {
        viewModel(cityLimit = 3)
        succeed(rome, paris, madrid, berlin)

        val restarted = viewModel(cityLimit = 3)
        fail()
        assertEquals(
            WeatherState(listOf(berlin, madrid, paris), moreInPaidVersion = true, noConnection = true),
            restarted.state.value,
        )
    }
}
