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

    /** Each request stays pending until the test answers it. */
    private class FakeSource : CitiesSource {
        val requests = mutableListOf<CompletableDeferred<List<City>>>()

        override suspend fun cities(): List<City> =
            CompletableDeferred<List<City>>().also { requests += it }.await()

        fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
        fun fail() = requests.last().completeExceptionally(IOException("unreachable"))
    }

    private val paris = City("Paris", 12.4)
    private val oslo = City("Oslo", -3.0)
    private val source = FakeSource()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `the cities are requested at the start, and shown in alphabetical order`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again, and replaces them`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        source.succeed(paris, oslo)

        viewModel.refresh()
        assertEquals(2, source.requests.size)
        source.succeed(City("Paris", 15.0))
        assertEquals(WeatherState(listOf(City("Paris", 15.0))), viewModel.state.value)
    }

    @Test
    fun `a failure at the start shows no connection`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        source.fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities on screen`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        source.succeed(paris)
        viewModel.refresh()
        source.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        source.fail()

        viewModel.refresh()
        assertEquals(true, viewModel.state.value.noConnection)

        source.succeed(paris)
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    @Test
    fun `the answer to an older request is ignored`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        viewModel.refresh()
        source.succeed(paris)

        source.requests.first().complete(listOf(oslo))
        assertEquals(WeatherState(listOf(paris)), viewModel.state.value)
    }

    private val four = arrayOf(paris, City("Zurich", 8.0), oslo, City("Bern", 4.0))

    @Test
    fun `the free edition shows the first three in alphabetical order, and suggests the paid one`() {
        val viewModel = WeatherViewModel(source, Edition.FREE)
        source.succeed(*four)
        val expected = WeatherState(listOf(City("Bern", 4.0), oslo, paris), suggestPaidVersion = true)
        assertEquals(expected, viewModel.state.value)

        viewModel.refresh()
        source.fail()
        assertEquals(expected.copy(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `the free edition stops suggesting the paid one when there are no more cities`() {
        val viewModel = WeatherViewModel(source, Edition.FREE)
        source.succeed(*four)
        viewModel.refresh()
        source.succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `the paid edition shows all the cities, and suggests nothing`() {
        val viewModel = WeatherViewModel(source, Edition.PAID)
        source.succeed(*four)
        assertEquals(
            WeatherState(listOf(City("Bern", 4.0), oslo, paris, City("Zurich", 8.0))),
            viewModel.state.value,
        )
    }
}
