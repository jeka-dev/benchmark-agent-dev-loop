package com.example.weather

import java.io.IOException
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

/** Rules of the editions. The last test checks the edition being built: run the tests with each flavor. */
@OptIn(ExperimentalCoroutinesApi::class)
class EditionTest {

    private val free = 3
    private val paid = Int.MAX_VALUE
    private val store = MemoryCityStore()
    private var answer: () -> List<City> = { emptyList() }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun cities(vararg names: String) = names.map { City(it, 10.0) }

    private fun viewModel(maxCities: Int) = WeatherViewModel({ answer() }, store, maxCities)

    private fun WeatherViewModel.names() = state.value.cities.map { it.name }

    @Test
    fun `free shows the first three cities in alphabetical order, and the text`() {
        answer = { cities("Rome", "Paris", "Oslo", "Athens") }
        val viewModel = viewModel(free)
        assertEquals(listOf("Athens", "Oslo", "Paris"), viewModel.names())
        assertTrue(viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `free does not show the text when there are no more than three cities`() {
        for (names in listOf(arrayOf(), arrayOf("Oslo"), arrayOf("Athens", "Oslo", "Paris"))) {
            answer = { cities(*names) }
            val viewModel = viewModel(free)
            assertEquals(names.toList(), viewModel.names())
            assertFalse(viewModel.state.value.moreInPaidVersion)
        }
    }

    @Test
    fun `free keeps the cities and the text when a request fails, then follows the next answer`() {
        answer = { cities("Rome", "Paris", "Oslo", "Athens") }
        val viewModel = viewModel(free)
        val before = viewModel.state.value

        answer = { throw IOException() }
        viewModel.refresh()
        assertEquals(before.copy(noConnection = true), viewModel.state.value)

        answer = { cities("Rome") }
        viewModel.refresh()
        assertEquals(WeatherState(cities("Rome")), viewModel.state.value)
    }

    @Test
    fun `the last cities received follow the rules of the edition`() {
        store.cities = cities("Rome", "Paris", "Oslo", "Athens")
        answer = { throw IOException() }
        val inFree = viewModel(free)
        assertEquals(listOf("Athens", "Oslo", "Paris"), inFree.names())
        assertTrue(inFree.state.value.moreInPaidVersion)
        val inPaid = viewModel(paid)
        assertEquals(listOf("Athens", "Oslo", "Paris", "Rome"), inPaid.names())
        assertFalse(inPaid.state.value.moreInPaidVersion)
    }

    @Test
    fun `paid shows all the cities, and never the text`() {
        answer = { (1..100).map { City("City $it", 10.0) } }
        val viewModel = viewModel(paid)
        assertEquals(100, viewModel.names().size)
        assertFalse(viewModel.state.value.moreInPaidVersion)
    }

    @Test
    fun `the edition being built has its own application id and limit`() {
        val expected = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to free
            "paid" -> "com.example.weather.paid" to paid
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(expected, BuildConfig.APPLICATION_ID to BuildConfig.MAX_CITIES)
    }
}
