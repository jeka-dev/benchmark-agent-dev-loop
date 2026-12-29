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

    /** Every request made, in order; each one waits until the test answers it. */
    private val requests = mutableListOf<CompletableDeferred<List<City>>>()
    private val source = CitiesSource {
        CompletableDeferred<List<City>>().also { requests += it }.await()
    }

    private class FakeSavedCities(var cities: List<City> = emptyList()) : SavedCities {
        override suspend fun load() = cities
        override suspend fun save(cities: List<City>) {
            this.cities = cities
        }
    }

    private val saved = FakeSavedCities()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun succeed(vararg cities: City) = requests.last().complete(cities.toList())
    private fun fail() = requests.last().completeExceptionally(IOException("unreachable"))

    @Test
    fun `cities are requested at start and shown in alphabetical order`() {
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        assertEquals(1, requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh requests the cities again`() {
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        succeed(paris)

        viewModel.refresh()
        assertEquals(2, requests.size)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `failure of the first request is reported`() {
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        fail()
        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `failure keeps the cities, and is reported until a request succeeds`() {
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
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
    fun `a late answer does not replace the one of a newer request`() {
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        viewModel.refresh()
        succeed(oslo)

        requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    private val berlin = City("Berlin", 7.0)
    private val rome = City("Rome", 21.0)

    @Test
    fun `free edition shows the first three cities in alphabetical order`() {
        val viewModel = WeatherViewModel(source, saved, Edition.FREE)
        succeed(rome, paris, oslo, berlin)
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), hasHiddenCities = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `free edition hides nothing when there are three cities or fewer`() {
        val viewModel = WeatherViewModel(source, saved, Edition.FREE)
        succeed(paris, oslo, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris)), viewModel.state.value)

        viewModel.refresh()
        succeed()
        assertEquals(WeatherState(), viewModel.state.value)
    }

    @Test
    fun `paid edition shows all the cities`() {
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        succeed(rome, paris, oslo, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun `failure in the free edition still says that cities are hidden`() {
        val viewModel = WeatherViewModel(source, saved, Edition.FREE)
        succeed(rome, paris, oslo, berlin)
        viewModel.refresh()
        fail()
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), hasHiddenCities = true, noConnection = true),
            viewModel.state.value,
        )
    }

    @Test
    fun `saved cities are shown at start, and stay when the request fails`() {
        saved.cities = listOf(paris, oslo)
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `received cities replace the saved ones`() {
        saved.cities = listOf(paris)
        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
        assertEquals(listOf(oslo), saved.cities)
    }

    @Test
    fun `failure keeps the saved cities for the next start`() {
        WeatherViewModel(source, saved, Edition.PAID)
        succeed(paris)
        WeatherViewModel(source, saved, Edition.PAID)
        fail()

        val viewModel = WeatherViewModel(source, saved, Edition.PAID)
        fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `an empty list received replaces the saved cities`() {
        saved.cities = listOf(paris)
        WeatherViewModel(source, saved, Edition.PAID)
        succeed()
        assertEquals(emptyList<City>(), saved.cities)
    }

    @Test
    fun `free edition limits the saved cities too`() {
        saved.cities = listOf(rome, paris, oslo, berlin)
        val viewModel = WeatherViewModel(source, saved, Edition.FREE)
        fail()
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), hasHiddenCities = true, noConnection = true),
            viewModel.state.value,
        )
    }
}
