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

/** What is on screen. [cities] only has those that the edition shows. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Some cities are only in the paid version. */
    val hasMoreCities: Boolean = false,
)

/** @param maxCities how many cities this edition shows, the first ones in alphabetical order. */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Shows the last cities received, until the server answers. */
    private val loading = viewModelScope.launch { show(store.load()) }

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities again. It replaces a request still in progress, so the last one wins. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            loading.join() // The stored cities never replace newer ones
            try {
                val cities = source.cities()
                store.save(cities)
                show(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        _state.value = WeatherState(
            cities = cities.sortedByName().take(maxCities),
            hasMoreCities = cities.size > maxCities,
        )
    }
}
