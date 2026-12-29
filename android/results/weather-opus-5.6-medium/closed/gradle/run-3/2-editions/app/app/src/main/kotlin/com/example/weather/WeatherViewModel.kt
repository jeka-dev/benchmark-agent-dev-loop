package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class WeatherState(
    val cities: List<City> = emptyList(),
    /** Whether the edition hides some of the cities the server sent. */
    val hasHiddenCities: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(
    private val source: CitiesSource,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. A request still running is dropped: only the latest one counts. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().sortedAlphabetically()
                val shown = edition.shownAmong(cities)
                _state.value = WeatherState(shown, hasHiddenCities = shown.size < cities.size)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
