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

    /** Holds each request until the test answers it. */
    private class FakeSource : CitiesSource {
        val requests = mutableListOf<CompletableDeferred<List<City>>>()

        override suspend fun cities(): List<City> =
            CompletableDeferred<List<City>>().also { requests += it }.await()

        fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
        fun fail() = requests.last().completeExceptionally(IOException("down"))
    }

    private val source = FakeSource()
    private val paris = City("Paris", 12.4)
    private val berlin = City("Berlin", 7.6)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts`() {
        val model = WeatherViewModel(source)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), model.state.value)
    }

    @Test
    fun `shows the cities in alphabetical order`() {
        val model = WeatherViewModel(source)
        source.succeed(paris, berlin)
        assertEquals(WeatherState(listOf(berlin, paris)), model.state.value)
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val model = WeatherViewModel(source)
        source.succeed(paris, berlin)
        model.refresh()
        assertEquals(2, source.requests.size)
        val warmer = paris.copy(temperature = 20.0)
        source.succeed(warmer)
        assertEquals(WeatherState(listOf(warmer)), model.state.value)
    }

    @Test
    fun `failure of the first request shows no connection`() {
        val model = WeatherViewModel(source)
        source.fail()
        assertEquals(WeatherState(noConnection = true), model.state.value)
    }

    @Test
    fun `failure keeps the cities on screen`() {
        val model = WeatherViewModel(source)
        source.succeed(paris)
        model.refresh()
        source.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), model.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val model = WeatherViewModel(source)
        source.fail()
        model.refresh()
        assertEquals(true, model.state.value.noConnection)
        source.succeed(paris)
        assertEquals(WeatherState(listOf(paris)), model.state.value)
    }

    @Test
    fun `a late answer to an older request is ignored`() {
        val model = WeatherViewModel(source)
        model.refresh()
        source.succeed(paris)
        source.requests.first().complete(listOf(berlin))
        assertEquals(WeatherState(listOf(paris)), model.state.value)
    }
}
