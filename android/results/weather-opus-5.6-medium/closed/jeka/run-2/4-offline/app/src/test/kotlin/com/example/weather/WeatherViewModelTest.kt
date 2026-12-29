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
    private val store = FakeCityStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(1, source.requests.size)
        assertEquals(WeatherState(), viewModel.state.value)

        source.succeed(paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun `a first request that fails shows no connection`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        source.fail()
        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun `cities stay after a failure, and no connection disappears only on success`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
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
    fun `the answer of a replaced request is ignored`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        viewModel.refresh()
        source.succeed(oslo)
        source.requests.first().complete(listOf(paris))
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun `the free edition keeps the first three cities in alphabetical order, and offers the paid one`() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(*cities("Rome", "Paris", "Berlin", "Oslo"))
        val expected = WeatherState(cities("Berlin", "Oslo", "Paris").toList(), hasMoreInPaidVersion = true)
        assertEquals(expected, viewModel.state.value)

        viewModel.refresh()
        source.fail()
        assertEquals(expected.copy(noConnection = true), viewModel.state.value)
    }

    @Test
    fun `the free edition does not offer the paid one when it shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(*cities("Berlin", "Oslo", "Paris", "Rome"))
        viewModel.refresh()
        source.succeed(*cities("Berlin", "Oslo", "Paris"))
        assertEquals(WeatherState(cities("Berlin", "Oslo", "Paris").toList()), viewModel.state.value)
    }

    @Test
    fun `the paid edition shows all the cities`() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        source.succeed(*cities("Berlin", "Oslo", "Paris", "Rome"))
        assertEquals(WeatherState(cities("Berlin", "Oslo", "Paris", "Rome").toList()), viewModel.state.value)
    }

    @Test
    fun `the last cities received are shown at once, and stay without connection`() {
        WeatherViewModel(source, store, Edition.PAID)
        source.succeed(paris, oslo)

        val reopened = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(WeatherState(listOf(oslo, paris)), reopened.state.value)
        source.fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), reopened.state.value)

        reopened.refresh()
        source.succeed(paris)
        assertEquals(WeatherState(listOf(paris)), reopened.state.value)
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `a failure keeps the cities saved`() {
        store.saved = listOf(paris)
        WeatherViewModel(source, store, Edition.PAID)
        source.fail()
        assertEquals(listOf(paris), store.saved)
    }

    @Test
    fun `the free edition limits the saved cities too`() {
        store.saved = cities("Rome", "Paris", "Berlin", "Oslo").toList()
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        source.fail()
        val expected = WeatherState(
            cities("Berlin", "Oslo", "Paris").toList(), noConnection = true, hasMoreInPaidVersion = true
        )
        assertEquals(expected, viewModel.state.value)
    }

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }.toTypedArray()
}
