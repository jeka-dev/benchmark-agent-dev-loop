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
    val noConnection: Boolean = false,
    /** Whether the edition hides some of the cities. */
    val hasMoreInPaidVersion: Boolean = false,
)

/** Requests the cities when created, and keeps them when the screen rotates. */
class WeatherViewModel(
    private val source: CitySource,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an older answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.fetch().inAlphabeticalOrder()
                _state.value = WeatherState(
                    cities = cities.take(edition.maxCities),
                    hasMoreInPaidVersion = cities.size > edition.maxCities,
                )
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
