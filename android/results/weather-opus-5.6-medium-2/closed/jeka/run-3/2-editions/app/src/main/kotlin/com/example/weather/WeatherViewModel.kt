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
    /** True when the edition hides some of the cities received. */
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Requests the cities when created, and on each [refresh]. Survives the rotation of the screen.
 *
 * @param maxCities how many cities the edition shows, the first ones in alphabetical order.
 */
class WeatherViewModel(private val source: CitySource, private val maxCities: Int) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().inAlphabeticalOrder()
                mutableState.value = WeatherState(cities.take(maxCities), moreInPaidVersion = cities.size > maxCities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
