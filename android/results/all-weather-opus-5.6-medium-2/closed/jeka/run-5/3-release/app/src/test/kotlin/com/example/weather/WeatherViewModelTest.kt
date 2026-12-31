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
    private val oslo = City("Oslo", -3.0)
    private val source = FakeCitySource()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start and sorts them`() {
        val viewModel = WeatherViewModel(source)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source)
        source.fail()
        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities and the message stays until a success`() {
        val viewModel = WeatherViewModel(source)
        source.succeed(paris)

        viewModel.refresh()
        source.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        source.succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a former request that ends late is ignored`() {
        val viewModel = WeatherViewModel(source)
        viewModel.refresh()
        source.succeed(oslo)

        source.requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private val rome = City("Rome", 21.0)
    private val athens = City("Athens", 25.7)

    @Test
    fun `a limited edition shows the first cities in alphabetical order and tells there are more`() {
        val viewModel = WeatherViewModel(source, maxCities = 3)
        source.succeed(rome, paris, oslo, athens)
        assertEquals(WeatherState(listOf(athens, oslo, paris), hasMoreCities = true), viewModel.state.value)
    }

    @Test
    fun `a limited edition has nothing more when it shows all the cities`() {
        val viewModel = WeatherViewModel(source, maxCities = 3)
        source.succeed(rome, paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the limited cities and tells there are still more`() {
        val viewModel = WeatherViewModel(source, maxCities = 3)
        source.succeed(rome, paris, oslo, athens)
        viewModel.refresh()
        source.fail()
        assertEquals(
            WeatherState(listOf(athens, oslo, paris), noConnection = true, hasMoreCities = true),
            viewModel.state.value,
        )
    }
}
