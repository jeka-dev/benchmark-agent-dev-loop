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
    /** Some cities are left out, as this edition limits their number. */
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the last cities received, and requests them when created, then on each [refresh].
 * Keeps the first [maxCities] in alphabetical order.
 */
class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null
    private var restored = false

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slower, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                mutableState.value = stateOf(store.load())
                restored = true
            }
            try {
                val cities = source.cities()
                // Saved first, so that cities seen on screen are always found at the next start.
                store.save(cities)
                mutableState.value = stateOf(cities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.sortedByName().take(maxCities),
        moreInPaidVersion = cities.size > maxCities,
    )
}
