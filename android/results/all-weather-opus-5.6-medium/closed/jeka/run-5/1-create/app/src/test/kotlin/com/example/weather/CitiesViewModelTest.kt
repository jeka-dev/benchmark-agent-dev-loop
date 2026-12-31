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
class CitiesViewModelTest {

    private val paris = City("Paris", 12.4)
    private val berlin = City("Berlin", 8.0)
    private val source = FakeCitySource()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `requests the cities when it starts, and sorts them`() {
        val viewModel = CitiesViewModel(source)
        assertEquals(1, source.requests.size)
        assertEquals(CitiesState(), viewModel.state.value)

        source.succeed(paris, berlin)
        assertEquals(CitiesState(listOf(berlin, paris)), viewModel.state.value)
    }

    @Test
    fun `refresh replaces the cities`() {
        val viewModel = CitiesViewModel(source)
        source.succeed(paris)

        viewModel.refresh()
        assertEquals(2, source.requests.size)
        source.succeed(berlin)

        assertEquals(CitiesState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `a failure keeps the cities, and is shown until a request succeeds`() {
        val viewModel = CitiesViewModel(source)
        source.succeed(paris)

        viewModel.refresh()
        source.fail()
        assertEquals(CitiesState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals(CitiesState(listOf(paris), noConnection = true), viewModel.state.value)

        source.succeed(berlin)
        assertEquals(CitiesState(listOf(berlin)), viewModel.state.value)
    }

    @Test
    fun `a late answer to an older request is ignored`() {
        val viewModel = CitiesViewModel(source)
        viewModel.refresh()

        source.succeed(berlin)
        source.requests.first().complete(listOf(paris))

        assertEquals(CitiesState(listOf(berlin)), viewModel.state.value)
    }
}
