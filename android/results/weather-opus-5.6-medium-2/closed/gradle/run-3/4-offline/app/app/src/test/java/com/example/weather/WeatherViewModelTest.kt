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
    private val lyon = City("Lyon", 15.0)

    /** The requests received, answered by the tests. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitySource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private val store = FakeCityStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun fail() = requests.last().completeExceptionally(IOException())

    @Test
    fun `cities are requested at start, and sorted`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        requests.last().complete(listOf(paris, lyon))

        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        requests.last().complete(listOf(paris))

        viewModel.refresh()
        assertEquals(2, requests.size)
        requests.last().complete(listOf(lyon))

        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `a failure at start is reported`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        fail()

        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and is reported until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        requests.last().complete(listOf(paris))

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        requests.last().complete(listOf(lyon))
        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    @Test
    fun `the last request wins over the one in progress`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        viewModel.refresh()
        val (first, second) = requests

        second.complete(listOf(lyon))
        first.complete(listOf(paris))

        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }

    private fun stateOf(edition: Edition, cities: List<City>): WeatherState {
        val viewModel = WeatherViewModel(source, store, edition)
        requests.last().complete(cities)
        return viewModel.state.value
    }

    @Test
    fun `the free edition has the first three cities in alphabetical order, and tells there are more`() {
        assertEquals(
            WeatherState(cities("Amiens", "Lyon", "Nice"), moreInPaidVersion = true),
            stateOf(Edition.FREE, cities("Paris", "Nice", "Lyon", "Amiens")),
        )
    }

    @Test
    fun `the free edition doesn't tell there are more cities when it has them all`() {
        assertEquals(
            WeatherState(cities("Lyon", "Nice", "Paris")),
            stateOf(Edition.FREE, cities("Paris", "Nice", "Lyon")),
        )
        assertEquals(WeatherState(), stateOf(Edition.FREE, emptyList()))
    }

    @Test
    fun `the paid edition has all the cities`() {
        assertEquals(
            WeatherState(cities("Amiens", "Lyon", "Nice", "Paris")),
            stateOf(Edition.PAID, cities("Paris", "Nice", "Lyon", "Amiens")),
        )
    }

    @Test
    fun `the free edition follows the number of cities, and a failure changes nothing to it`() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        requests.last().complete(cities("Amiens", "Lyon", "Nice", "Paris"))

        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(cities("Amiens", "Lyon", "Nice"), moreInPaidVersion = true, noConnection = true),
            viewModel.state.value,
        )

        viewModel.refresh()
        requests.last().complete(cities("Paris"))
        assertEquals(WeatherState(cities("Paris")), viewModel.state.value)
    }

    @Test
    fun `the saved cities are shown at start, and stay when the request fails`() {
        store.saved = listOf(paris, lyon)
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(WeatherState(listOf(lyon, paris)), viewModel.state.value)

        fail()

        assertEquals(WeatherState(listOf(lyon, paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `the cities received replace the saved ones`() {
        store.saved = listOf(paris)
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        requests.last().complete(listOf(lyon))

        assertEquals(WeatherState(listOf(lyon)), viewModel.state.value)
        assertEquals(listOf(lyon), store.saved)
    }

    @Test
    fun `a failure keeps the saved cities`() {
        store.saved = listOf(paris)
        WeatherViewModel(source, store, Edition.PAID)
        fail()

        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `the free edition follows its rules with the saved cities`() {
        val all = cities("Paris", "Nice", "Lyon", "Amiens")
        stateOf(Edition.FREE, all)
        assertEquals(all, store.saved)

        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        fail()

        assertEquals(
            WeatherState(cities("Amiens", "Lyon", "Nice"), moreInPaidVersion = true, noConnection = true),
            viewModel.state.value,
        )
    }
}
