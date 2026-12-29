package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Whether this edition hides some cities, that the paid version shows. */
    val hasMoreCities: Boolean = false,
)

/**
 * Shows the last cities received when created, and requests them, then again on each [refresh].
 *
 * @param maxCities how many cities of the list this edition shows.
 */
class WeatherViewModel(
    private val api: WeatherApi,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var restored = false
    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow, older one must not overwrite its result
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                _state.value = stateOf(store.load())
                restored = true
            }
            try {
                val cities = api.cities()
                store.save(cities)
                _state.value = stateOf(cities)
            } catch (_: IOException) {
                ensureActive()
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.inAlphabeticalOrder().take(maxCities),
        hasMoreCities = cities.size > maxCities,
    )
}
