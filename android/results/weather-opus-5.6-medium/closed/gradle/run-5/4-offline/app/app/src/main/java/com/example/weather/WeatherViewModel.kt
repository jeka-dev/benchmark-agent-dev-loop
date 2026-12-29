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
    /** Whether the edition leaves out some of the cities received. */
    val hasMoreCities: Boolean = false,
)

class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val cityLimit: Int?,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    /** Shows the last cities received, while waiting for the first answer. */
    private val restoration = viewModelScope.launch { show(store.load()) }

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an older answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            try {
                val cities = source.cities()
                show(cities)
                store.save(cities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(received: List<City>) {
        val cities = received.alphabetical()
        val shown = if (cityLimit == null) cities else cities.take(cityLimit)
        mutableState.value = WeatherState(shown, hasMoreCities = shown.size < cities.size)
    }
}
