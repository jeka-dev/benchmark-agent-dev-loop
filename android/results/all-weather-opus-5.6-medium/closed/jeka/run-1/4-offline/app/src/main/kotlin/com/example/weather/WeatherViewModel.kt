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

/** What is on screen. [moreCities] tells that the edition leaves out some of the cities. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val moreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the last cities received, and requests them again when created, then at each [refresh].
 * Keeps the first [maxCities].
 */
class WeatherViewModel(
    private val api: WeatherApi,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private val restoration = viewModelScope.launch { _state.value = stateOf(store.load()) }
    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: a late answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            try {
                val cities = api.cities()
                _state.value = stateOf(cities)
                store.save(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) =
        WeatherState(cities.alphabetical().take(maxCities), moreCities = cities.size > maxCities)
}
