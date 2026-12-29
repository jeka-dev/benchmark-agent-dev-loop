package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Whether the edition hides some of the cities. */
    val hasMoreInPaidVersion: Boolean = false,
)

/**
 * When created, shows the last cities received and requests the current ones. Keeps them when the screen rotates.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private val restoration = viewModelScope.launch { _state.value = stateOf(store.load()) }
    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an older answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            try {
                val cities = source.fetch()
                _state.value = stateOf(cities)
                // Even if the screen is closed, or the cities requested again, in the meantime
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.inAlphabeticalOrder().take(edition.maxCities),
        hasMoreInPaidVersion = cities.size > edition.maxCities,
    )
}
