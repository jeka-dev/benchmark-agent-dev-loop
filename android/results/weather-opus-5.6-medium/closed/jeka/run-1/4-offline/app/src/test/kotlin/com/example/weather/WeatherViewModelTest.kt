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
    private val rome = City("Rome", 21.5)
    private val berlin = City("Berlin", 7.2)
    private val source = FakeCitiesSource()
    private val store = FakeCitiesStore()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun requestsTheCitiesAtStartAndSortsThem() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        assertEquals(1, source.requests.size)

        source.succeed(paris, oslo)

        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)
    }

    @Test
    fun failureAtStartIsReported() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)

        source.fail()

        assertEquals(WeatherState(emptyList(), noConnection = true), viewModel.state.value)
    }

    @Test
    fun failureKeepsTheCitiesUntilARequestSucceeds() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(paris)

        viewModel.refresh()
        source.fail()
        assertEquals(WeatherState(listOf(paris), noConnection = true), viewModel.state.value)

        viewModel.refresh()
        assertEquals("still shown while requesting", true, viewModel.state.value.noConnection)
        source.succeed(oslo)
        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun anOlderAnswerNeverReplacesANewerOne() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        viewModel.refresh()

        source.succeed(oslo)
        source.requests.first().complete(listOf(paris))

        assertEquals(WeatherState(listOf(oslo)), viewModel.state.value)
    }

    @Test
    fun freeEditionShowsTheFirstThreeInAlphabeticalOrderAndOffersThePaidVersion() {
        val viewModel = WeatherViewModel(source, store, Edition.FREE)
        source.succeed(rome, paris, oslo, berlin)
        assertEquals(WeatherState(listOf(berlin, oslo, paris), offersPaidVersion = true), viewModel.state.value)

        viewModel.refresh()
        source.fail()
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), offersPaidVersion = true, noConnection = true),
            viewModel.state.value,
        )

        viewModel.refresh()
        source.succeed(rome, paris, oslo)
        assertEquals(WeatherState(listOf(oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun paidEditionShowsAllTheCities() {
        val viewModel = WeatherViewModel(source, store, Edition.PAID)

        source.succeed(rome, paris, oslo, berlin)

        assertEquals(WeatherState(listOf(berlin, oslo, paris, rome)), viewModel.state.value)
    }

    @Test
    fun theLastCitiesReceivedAreShownAtStartThenKeptWithoutConnection() {
        store.saved = listOf(paris, oslo)

        val viewModel = WeatherViewModel(source, store, Edition.PAID)
        assertEquals(WeatherState(listOf(oslo, paris)), viewModel.state.value)

        source.fail()
        assertEquals(WeatherState(listOf(oslo, paris), noConnection = true), viewModel.state.value)
        assertEquals(listOf(paris, oslo), store.saved)

        viewModel.refresh()
        source.succeed(rome)
        assertEquals(WeatherState(listOf(rome)), viewModel.state.value)
    }

    @Test
    fun allTheCitiesReceivedAreSavedWhateverTheEdition() {
        WeatherViewModel(source, store, Edition.FREE)
        source.succeed(rome, paris, oslo, berlin)
        assertEquals(listOf(rome, paris, oslo, berlin), store.saved)

        val reopened = WeatherViewModel(source, store, Edition.FREE)
        source.fail()
        assertEquals(
            WeatherState(listOf(berlin, oslo, paris), offersPaidVersion = true, noConnection = true),
            reopened.state.value,
        )
    }
}
