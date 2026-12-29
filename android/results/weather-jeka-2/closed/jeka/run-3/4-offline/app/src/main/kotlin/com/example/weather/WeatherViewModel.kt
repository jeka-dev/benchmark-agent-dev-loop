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
    /** The ones to show, in alphabetical order. */
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** True if this edition leaves out some cities. */
    val hasMoreCities: Boolean = false,
)

/**
 * When created, shows the last cities received, and requests them again. It survives the rotation of the screen.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var storeIsRead = false
    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that a late answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!storeIsRead) {
                mutableState.value = stateOf(store.load())
                storeIsRead = true
            }
            try {
                val cities = source.fetch()
                mutableState.value = stateOf(cities)
                store.save(cities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.sortedAlphabetically().take(maxCities),
        hasMoreCities = cities.size > maxCities,
    )
}
