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
    /** Some cities are left out, as this edition is limited. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Requests the cities when created, so once per start of the screen, and not at each rotation.
 * Shows only the first [maxCities] ones: the limit of the edition.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow former one must not overwrite its result
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().inAlphabeticalOrder()
                mutableState.value = WeatherState(cities.take(maxCities), hasMoreCities = cities.size > maxCities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
