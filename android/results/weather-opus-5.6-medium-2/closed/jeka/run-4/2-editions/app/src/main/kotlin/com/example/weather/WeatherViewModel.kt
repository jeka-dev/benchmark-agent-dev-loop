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
 * Requests the cities when created, then on each [refresh].
 *
 * @param maxCities how many cities of the list this edition shows.
 */
class WeatherViewModel(private val api: WeatherApi, private val maxCities: Int) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow, older one must not overwrite its result
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = api.cities().inAlphabeticalOrder()
                _state.value = WeatherState(
                    cities = cities.take(maxCities),
                    hasMoreCities = cities.size > maxCities,
                )
            } catch (_: IOException) {
                ensureActive()
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
