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
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
)

/** Requests the cities when it is created, and on each [refresh]. */
class WeatherViewModel(private val source: CitySource) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slower, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().alphabetical()
                _state.value = WeatherState(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
