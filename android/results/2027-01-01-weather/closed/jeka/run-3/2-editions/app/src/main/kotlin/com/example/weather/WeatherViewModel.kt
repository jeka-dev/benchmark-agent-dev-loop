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
    /** Some cities are left out by this edition. */
    val moreInPaidVersion: Boolean = false
)

/** Requests the cities when created, so once per start of the screen: a rotation keeps the instance. */
class WeatherViewModel(
    private val source: CitiesSource,
    private val maxCities: Int
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: an old answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().inAlphabeticalOrder()
                _state.value = WeatherState(
                    cities = cities.take(maxCities),
                    moreInPaidVersion = cities.size > maxCities
                )
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
