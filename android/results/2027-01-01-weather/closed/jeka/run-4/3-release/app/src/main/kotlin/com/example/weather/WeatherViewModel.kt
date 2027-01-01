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
    /** Some cities are left out: they are only in the paid version. */
    val moreInPaidVersion: Boolean = false,
)

/** Requests the cities when created, and keeps them when the activity is recreated, as on a rotation. */
class WeatherViewModel(private val source: CitySource, private val maxCities: Int) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: a late answer never overrides a more recent one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().alphabetical()
                mutableState.value = WeatherState(
                    cities = cities.take(maxCities),
                    moreInPaidVersion = cities.size > maxCities,
                )
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
