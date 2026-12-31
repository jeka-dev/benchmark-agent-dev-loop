package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [cities] are the ones to show, [moreCities] tells that the edition leaves others out. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val moreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the last cities received, then requests them when created and on each [refresh].
 * Only the first [maxCities] are shown.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null
    private var storeLoaded = false

    init {
        refresh()
    }

    /** The last request wins: the answer of a former one, still pending, is ignored. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!storeLoaded) {
                val stored = store.load()
                ensureActive()
                storeLoaded = true
                mutableState.value = stateOf(stored)
            }
            // A cancelled request can still end, with its answer or its own failure: hence ensureActive().
            try {
                val cities = source.cities()
                ensureActive()
                mutableState.value = stateOf(cities)
                // Cities that were shown are saved, even if the screen is closed or refreshed meanwhile.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                ensureActive()
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) =
        WeatherState(cities.inAlphabeticalOrder().take(maxCities), moreCities = cities.size > maxCities)
}
