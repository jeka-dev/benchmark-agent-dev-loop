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
    /** The cities to show, in order. */
    val cities: List<City> = emptyList(),
    /** True when this edition leaves some cities out. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/** Requests the cities when created, then at each [refresh]. */
class WeatherViewModel(
    private val source: CitySource,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow, older answer must not replace a newer one.
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.fetch().inAlphabeticalOrder()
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
