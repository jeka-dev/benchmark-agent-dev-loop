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

    private class FakeStore(var saved: List<City> = emptyList()) : CitiesStore {
        override suspend fun load() = saved
        override suspend fun save(cities: List<City>) {
            saved = cities
        }
    }

    private val source = FakeSource()
    private val store = FakeStore()
    private val paris = City("Paris", 12.4)
    private val berlin = City("Berlin", 7.6)
    private val oslo = City("Oslo", 1.2)
    private val rome = City("Rome", 18.6)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), model.state.value)
    }

    @Test
    fun `shows the cities in alphabetical order`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.succeed(paris, berlin)
        assertEquals(WeatherState(listOf(berlin, paris)), model.state.value)
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.succeed(paris, berlin)
        model.refresh()
        assertEquals(2, source.requests.size)
        val warmer = paris.copy(temperature = 20.0)
        source.succeed(warmer)
        assertEquals(WeatherState(listOf(warmer)), model.state.value)
    }

    @Test
    fun `failure of the first request shows no connection`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.fail()
        assertEquals(WeatherState(noConnection = true), model.state.value)
    }

    @Test
    fun `failure keeps the cities on screen`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.succeed(paris)
        model.refresh()
        source.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), model.state.value)
    }

    @Test
    fun `no connection stays until a request succeeds`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.fail()
        model.refresh()
        assertEquals(true, model.state.value.noConnection)
        source.succeed(paris)
        assertEquals(WeatherState(listOf(paris)), model.state.value)
    }

    @Test
    fun `a late answer to an older request is ignored`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        model.refresh()
        source.succeed(paris)
        source.requests.first().complete(listOf(berlin))
        assertEquals(WeatherState(listOf(paris)), model.state.value)
    }

    @Test
    fun `free edition shows the first three in alphabetical order, and that there are more`() {
        val model = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(paris, oslo, rome, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris), moreInPaid = true), model.state.value)
    }

    @Test
    fun `free edition stops telling there are more when there are not`() {
        val model = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(paris, oslo, rome, berlin)
        model.refresh()
        source.succeed(paris, oslo, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris)), model.state.value)
    }

    @Test
    fun `failure keeps what the free edition shows`() {
        val model = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(paris, oslo, rome, berlin)
        model.refresh()
        source.fail()
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), moreInPaid = true, noConnection = true),
            model.state.value,
        )
    }

    @Test
    fun `paid edition shows all the cities`() {
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.succeed(paris, oslo, rome, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris, rome)), model.state.value)
    }

    @Test
    fun `shows the last cities received as soon as it starts`() {
        store.saved = listOf(paris, berlin)
        val model = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(WeatherState(listOf(berlin, paris)), model.state.value)
        assertEquals(1, source.requests.size)
    }

    @Test
    fun `without connection, the last cities received are shown after a restart`() {
        WeatherViewModel(source, store, Edition.PAID)
        source.succeed(paris, City("Oslo", null))
        val restarted = WeatherViewModel(source, store, Edition.PAID)
        source.fail()
        assertEquals(
            WeatherState(listOf(City("Oslo", null), paris), noConnection = true),
            restarted.state.value,
        )
    }

    @Test
    fun `free edition keeps its limit and its text after a restart`() {
        WeatherViewModel(source, store, Edition.FREE)
        source.succeed(paris, oslo, rome, berlin)
        val restarted = WeatherViewModel(source, store, Edition.FREE)
        source.fail()
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), moreInPaid = true, noConnection = true),
            restarted.state.value,
        )
    }

    @Test
    fun `cities received replace the ones saved, a failure does not`() {
        store.saved = listOf(paris)
        val model = WeatherViewModel(source, store, Edition.PAID)
        source.succeed(berlin)
        assertEquals(WeatherState(listOf(berlin)), model.state.value)
        model.refresh()
        source.fail()
        assertEquals(listOf(berlin), store.saved)
    }
}
