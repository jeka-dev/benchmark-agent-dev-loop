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
    /** The server has more cities than this edition shows. */
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

/** @param cityLimit how many cities this edition shows, at most. */
class WeatherViewModel(
    private val cityLimit: Int,
    private val fetchCities: suspend () -> List<City>,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an old answer never hides a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = fetchCities().alphabetical()
                _state.value = WeatherState(
                    cities = cities.take(cityLimit),
                    moreInPaidVersion = cities.size > cityLimit,
                )
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
