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
 * Shows the last cities received, and requests them again when created, and on each [refresh].
 * Survives the rotation of the screen.
 *
 * @param maxCities how many cities the edition shows, the first ones in alphabetical order.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.inAlphabeticalOrder().take(maxCities),
        moreInPaidVersion = cities.size > maxCities,
    )

    fun refresh() {
        // Only the last request counts: a slow, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (mutableState.value.cities.isEmpty()) {
                val saved = store.load()
                mutableState.update { stateOf(saved).copy(noConnection = it.noConnection) }
            }
            try {
                val cities = source.cities()
                store.save(cities)
                mutableState.value = stateOf(cities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
