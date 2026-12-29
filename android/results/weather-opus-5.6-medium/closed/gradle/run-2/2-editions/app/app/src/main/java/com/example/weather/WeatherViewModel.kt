package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Whether the edition holds back some of the cities. */
    val moreCities: Boolean = false,
)

class WeatherViewModel(
    private val source: CitiesSource,
    /** How many cities to show, or null for all of them. */
    private val cityLimit: Int?,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slow, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().sortedAlphabetically()
                val shown = if (cityLimit == null) cities else cities.take(cityLimit)
                _state.value = WeatherState(shown, moreCities = shown.size < cities.size)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { WeatherViewModel(CitiesClient(), CITY_LIMIT) }
        }
    }
}
