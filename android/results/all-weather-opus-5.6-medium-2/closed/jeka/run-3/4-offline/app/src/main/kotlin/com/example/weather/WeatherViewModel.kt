package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class WeatherState(
    /** The cities to show, which are not all of them when [moreCities]. */
    val cities: List<City> = emptyList(),
    val moreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the last cities received, and requests them when created, then at each [refresh].
 * Survives the rotations of the screen.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var storeLoaded = false

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slow, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (!storeLoaded) {
                _state.value = stateOf(store.load())
                storeLoaded = true
            }
            try {
                val cities = source.cities()
                _state.value = stateOf(cities)
                // Even if the screen is closed or refreshed meanwhile
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities.sortedAlphabetically().take(maxCities),
        moreCities = cities.size > maxCities,
    )
}
