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
    private val store = FakeCitiesStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities at start, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.succeed(paris, berlin)

        assertEquals(WeatherState(listOf(berlin, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        source.succeed(paris)

        viewModel.refresh()
        assertEquals(2, source.requests.size)
        source.succeed(berlin)

        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `a failure at start shows no connection`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        source.fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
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
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        source.succeed(berlin)

        source.requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
    }


    private val four = listOf("Rome", "Paris", "Berlin", "Oslo").map { City(it, 10.0) }

    private fun names(viewModel: WeatherViewModel) = viewModel.state.value.cities.map { it.name }

    @Test
    fun `beyond the limit, only the first cities in alphabetical order are kept`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        source.succeed(*four.toTypedArray())

        assertEquals(listOf("Berlin", "Oslo", "Paris"), names(viewModel))
        assertEquals(true, viewModel.state.value.moreInPaidVersion)

        viewModel.refresh()
        source.fail()
        assertEquals(listOf("Berlin", "Oslo", "Paris"), names(viewModel))
        assertEquals("kept with the cities", true, viewModel.state.value.moreInPaidVersion)

        viewModel.refresh()
        source.succeed(*four.take(3).toTypedArray())
        assertEquals("exactly the limit", false, viewModel.state.value.moreInPaidVersion)
        assertEquals(3, names(viewModel).size)
    }

    @Test
    fun `without limit, all the cities are kept`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        source.succeed(*four.toTypedArray())

        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome"), names(viewModel))
        assertEquals(false, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `the last cities received are shown at the next start, without connection`() {
        WeatherViewModel(source, store, maxCities = 3)
        source.succeed(paris, berlin)

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        source.fail()

        assertEquals(WeatherState(listOf(berlin, paris), noConnection = true), restarted.state.value)
    }

    @Test
    fun `a failure does not forget the last cities received`() {
        store.saved = listOf(paris)
        WeatherViewModel(source, store, maxCities = 3)
        source.fail()

        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `the last cities received are replaced once a request succeeds`() {
        store.saved = listOf(paris)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)

        source.succeed(berlin)

        assertEquals(WeatherState(listOf(berlin)), viewModel.state.value)
        assertEquals(listOf(berlin), store.saved)
    }

    @Test
    fun `the limit applies to the last cities received`() {
        store.saved = four
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        source.fail()

        assertEquals(listOf("Berlin", "Oslo", "Paris"), names(viewModel))
        assertEquals(true, viewModel.state.value.moreInPaidVersion)
    }
}
