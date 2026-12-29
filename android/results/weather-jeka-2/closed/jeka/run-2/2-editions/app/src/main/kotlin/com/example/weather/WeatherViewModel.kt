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
    /** Some cities are not shown, because of the limit of this edition. */
    val hasMoreCities: Boolean = false,
)

/** @param maxCities how many cities this edition shows, at most. */
class WeatherViewModel(
    private val repository: CityRepository,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. The latest request wins: it cancels the one still running. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = repository.cities().sortedByName()
                _state.value = WeatherState(cities.take(maxCities), hasMoreCities = cities.size > maxCities)
            } catch (e: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
