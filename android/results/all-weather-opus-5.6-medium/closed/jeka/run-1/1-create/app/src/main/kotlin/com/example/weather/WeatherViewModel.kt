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

/** Requests the cities when created, then at each [refresh]. */
class WeatherViewModel(private val api: WeatherApi) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: a late answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = api.cities().alphabetical()
                _state.value = WeatherState(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
