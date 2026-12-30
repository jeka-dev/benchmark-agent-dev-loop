package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherState(
    /** The cities to show, in order. */
    val cities: List<City> = emptyList(),
    /** Whether the edition hides some cities. */
    val hasHiddenCities: Boolean = false,
    val noConnection: Boolean = false,
)

/** @param maxCities how many cities the edition shows. */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Shows the last cities received, until the first answer. */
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
                val cities = source.cities()
                _state.value = stateOf(cities)
                store.save(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.inAlphabeticalOrder().take(maxCities),
        hasHiddenCities = cities.size > maxCities,
    )
}
