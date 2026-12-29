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
    /** Whether to tell that the paid version shows more cities. */
    val getPaidVersion: Boolean = false,
)

/**
 * Shows the last cities received, then requests them, when created: thus once per start of the screen, not at each
 * rotation.
 */
class WeatherViewModel(
    private val service: CityService,
    private val store: CityStore,
    private val edition: Edition,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var restored = false
    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slow former one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                mutableState.value = stateOf(store.load())
                restored = true
            }
            try {
                val cities = service.cities()
                store.save(cities)
                mutableState.value = stateOf(cities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = edition.shown(cities.inAlphabeticalOrder()),
        getPaidVersion = edition.leavesOut(cities),
    )
}
