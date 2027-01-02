package com.example.weather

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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {

    private val paris = City("Paris", 12.4)
    private val oslo = City("Oslo", -3.0)

    /** One per request, in the order they were made. */
    private val answers = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource { CompletableDeferred<List<City>>().also { answers += it }.await() }

    private class MemoryStore(var cities: List<City> = emptyList()) : CitiesStore {
        override suspend fun load() = cities
        override suspend fun save(cities: List<City>) {
            this.cities = cities
        }
    }

    private val store = MemoryStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = answers.last().complete(cities.toList())
    private fun fail() = answers.last().completeExceptionally(IOException())

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(1, answers.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)

        viewModel.refresh()
        assertEquals(2, answers.size)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `a failure at the start is shown`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        fail()
        assertEquals(WeatherState(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and is shown until a request succeeds`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)

        viewModel.refresh()
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `the answer of a replaced request is ignored`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        viewModel.refresh()
        succeed(oslo)
        answers.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private val fourCities = arrayOf(paris, City("Zurich", 8.0), oslo, City("Athens", 20.0))

    @Test
    fun `a limited edition shows the first cities in alphabetical order, and tells there are more`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(*fourCities)
        assertEquals(listOf("Athens", "Oslo", "Paris"), viewModel.state.value.cities.map { it.name })
        assertEquals(true, viewModel.state.value.moreInPaidVersion)

        viewModel.refresh()
        fail()
        assertEquals(3, viewModel.state.value.cities.size)
        assertEquals(true, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `a limited edition does not tell there are more when all the cities are shown`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(*fourCities)
        viewModel.refresh()
        succeed(*fourCities.copyOf(3).requireNoNulls())
        assertEquals(3, viewModel.state.value.cities.size)
        assertEquals(false, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `an edition without limit shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, maxCities = Int.MAX_VALUE)
        succeed(*fourCities)
        assertEquals(4, viewModel.state.value.cities.size)
        assertEquals(false, viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `the last cities received are shown at the next start without connection`() {
        WeatherViewModel(source, store, maxCities = 3)
        succeed(paris, oslo)

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        assertEquals(WeatherState(listOf(oslo, paris)), restarted.state.value)
        fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), restarted.state.value)
    }

    @Test
    fun `a failure does not replace the last cities received`() {
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(paris)
        viewModel.refresh()
        fail()
        assertEquals(listOf(paris), store.cities)
    }

    @Test
    fun `the limit of the edition applies to the last cities received`() {
        WeatherViewModel(source, store, maxCities = 3)
        succeed(*fourCities)

        val restarted = WeatherViewModel(source, store, maxCities = 3)
        fail()
        assertEquals(listOf("Athens", "Oslo", "Paris"), restarted.state.value.cities.map { it.name })
        assertEquals(true, restarted.state.value.moreInPaidVersion)
    }

    @Test
    fun `cities received replace the former ones`() {
        store.cities = listOf(paris)
        val viewModel = WeatherViewModel(source, store, maxCities = 3)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), store.cities)
    }
}
