package com.example.weather

import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    /** Every request waits until the test answers it. */
    private class FakeSource : CitiesSource {
        val requests = mutableListOf<CompletableDeferred<List<City>>>()

        override suspend fun cities(): List<City> =
            CompletableDeferred<List<City>>().also { requests += it }.await()

        fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
        fun fail() = requests.last().completeExceptionally(IOException())
    }

    private class FakeStore(var cities: List<City> = emptyList()) : CitiesStore {
        /** Completed for the loading to end. */
        var loading = CompletableDeferred(Unit)

        override suspend fun load(): List<City> {
            loading.await()
            return cities
        }

        override suspend fun save(cities: List<City>) {
            this.cities = cities
        }
    }

    private val source = FakeSource()
    private val store = FakeStore()
    private val initialLocale = Locale.getDefault()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        Locale.setDefault(initialLocale)
    }

    private fun WeatherViewModel.names() = state.value.cities.map { it.name }

    @Test
    fun `requests the cities when it starts`() {
        val viewModel = WeatherViewModel(source, store, paid = true)

        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `shows the name and the rounded temperature`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.succeed(City("Paris", 12.4))

        assertEquals(WeatherState(listOf(CityItem("Paris", "12 °C"))), viewModel.state.value)
    }

    @Test
    fun `sorts the cities alphabetically, whatever the case and the accents`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.succeed(
            City("Zurich", 1.0),
            City("Évreux", 1.0),
            City("oslo", 1.0),
            City("Paris", 1.0),
            City("Florence", 1.0),
            City("Amsterdam", 1.0),
        )

        assertEquals(
            listOf("Amsterdam", "Évreux", "Florence", "oslo", "Paris", "Zurich"),
            viewModel.names(),
        )
    }

    @Test
    fun `rounds to the nearest integer`() {
        assertEquals("12 °C", formatTemperature(12.4))
        assertEquals("13 °C", formatTemperature(12.5))
        assertEquals("13 °C", formatTemperature(12.6))
        assertEquals("-3 °C", formatTemperature(-3.4))
        assertEquals("-4 °C", formatTemperature(-3.6))
        assertEquals("0 °C", formatTemperature(-0.4))
    }

    @Test
    fun `refresh requests the cities again and replaces them`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.succeed(City("Paris", 12.4), City("Rome", 20.0))

        viewModel.refresh()
        assertEquals(2, source.requests.size)
        assertEquals(listOf("Paris", "Rome"), viewModel.names())

        source.succeed(City("Paris", 15.0))
        assertEquals(listOf(CityItem("Paris", "15 °C")), viewModel.state.value.cities)
    }

    @Test
    fun `a failure of the first request shows no connection`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.succeed(City("Paris", 12.4))
        viewModel.refresh()
        source.fail()

        assertTrue(viewModel.state.value.noConnection)
        assertEquals(listOf("Paris"), viewModel.names())
    }

    @Test
    fun `no connection disappears only once a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.fail()

        viewModel.refresh()
        assertTrue(viewModel.state.value.noConnection)
        source.fail()
        assertTrue(viewModel.state.value.noConnection)

        viewModel.refresh()
        source.succeed(City("Paris", 12.4))
        assertFalse(viewModel.state.value.noConnection)
    }

    @Test
    fun `a late answer to a former request is ignored`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        viewModel.refresh()
        source.succeed(City("New", 1.0))
        source.requests.first().complete(listOf(City("Old", 1.0)))

        assertEquals(listOf("New"), viewModel.names())
        assertFalse(viewModel.state.value.noConnection)
    }

    private val four = arrayOf(
        City("Rome", 20.0),
        City("Paris", 12.4),
        City("Oslo", 3.0),
        City("Amsterdam", 8.6),
    )

    @Test
    fun `the free edition shows the first three cities in alphabetical order`() {
        val viewModel = WeatherViewModel(source, store, paid = false)
        source.succeed(*four)

        assertEquals(listOf("Amsterdam", "Oslo", "Paris"), viewModel.names())
        assertTrue(viewModel.state.value.suggestPaid)
    }

    @Test
    fun `the free edition does not suggest the paid one without more cities`() {
        val viewModel = WeatherViewModel(source, store, paid = false)
        assertFalse(viewModel.state.value.suggestPaid)

        source.succeed(*four.copyOf(3).requireNoNulls())
        assertEquals(listOf("Oslo", "Paris", "Rome"), viewModel.names())
        assertFalse(viewModel.state.value.suggestPaid)
    }

    @Test
    fun `the suggestion follows the last successful request`() {
        val viewModel = WeatherViewModel(source, store, paid = false)
        source.succeed(*four)

        viewModel.refresh()
        source.fail()
        assertEquals(listOf("Amsterdam", "Oslo", "Paris"), viewModel.names())
        assertTrue(viewModel.state.value.suggestPaid)
        assertTrue(viewModel.state.value.noConnection)

        viewModel.refresh()
        source.succeed(City("Paris", 12.4))
        assertFalse(viewModel.state.value.suggestPaid)
    }

    @Test
    fun `the paid edition shows all the cities and no suggestion`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.succeed(*four)

        assertEquals(listOf("Amsterdam", "Oslo", "Paris", "Rome"), viewModel.names())
        assertFalse(viewModel.state.value.suggestPaid)
    }

    @Test
    fun `a city without a temperature is shown with an en dash, among the others`() {
        val viewModel = WeatherViewModel(source, store, paid = true)
        source.succeed(City("Paris", 12.4), City("Oslo", null))

        assertEquals(
            WeatherState(listOf(CityItem("Oslo", "\u2013"), CityItem("Paris", "12 °C"))),
            viewModel.state.value,
        )
    }

    @Test
    fun `without connection, a new start shows the last cities received`() {
        WeatherViewModel(source, store, paid = true)
        source.succeed(City("Rome", 20.0))
        val first = WeatherViewModel(source, store, paid = true)
        source.succeed(City("Paris", 12.4), City("Oslo", null))
        first.refresh()
        source.fail()

        val second = WeatherViewModel(source, store, paid = true)
        source.fail()
        assertEquals(
            WeatherState(
                listOf(CityItem("Oslo", "\u2013"), CityItem("Paris", "12 °C")),
                noConnection = true,
            ),
            second.state.value,
        )
    }

    @Test
    fun `the last cities are shown until the server answers`() {
        store.cities = listOf(City("Paris", 12.4))
        val viewModel = WeatherViewModel(source, store, paid = true)
        assertEquals(WeatherState(listOf(CityItem("Paris", "12 °C"))), viewModel.state.value)

        source.succeed(City("Rome", 20.0))
        assertEquals(WeatherState(listOf(CityItem("Rome", "20 °C"))), viewModel.state.value)
    }

    @Test
    fun `a refresh while the last cities are loading does not lose them`() {
        store.cities = listOf(City("Paris", 12.4))
        store.loading = CompletableDeferred()
        val viewModel = WeatherViewModel(source, store, paid = true)
        viewModel.refresh()
        store.loading.complete(Unit)
        source.fail()

        assertEquals(listOf("Paris"), viewModel.names())
        assertTrue(viewModel.state.value.noConnection)
    }

    @Test
    fun `the free edition limits the last cities received too`() {
        store.cities = four.toList()
        val viewModel = WeatherViewModel(source, store, paid = false)
        source.fail()

        assertEquals(listOf("Amsterdam", "Oslo", "Paris"), viewModel.names())
        assertTrue(viewModel.state.value.suggestPaid)
        assertTrue(viewModel.state.value.noConnection)
    }
}
