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
    /** The cities to show: those the edition gives access to. */
    val cities: List<City> = emptyList(),
    /** Whether the paid version would show more cities. */
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(private val source: CitySource, private val maxCities: Int) : ViewModel() {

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
                val cities = source.fetch().sortedByName()
                _state.value = WeatherState(cities.take(maxCities), moreInPaidVersion = cities.size > maxCities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
