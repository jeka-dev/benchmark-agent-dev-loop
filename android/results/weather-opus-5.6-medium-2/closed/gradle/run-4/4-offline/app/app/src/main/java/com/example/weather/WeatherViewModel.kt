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
    /** Whether the edition leaves out some of the cities received. */
    val citiesLeftOut: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the cities saved in [store] when it is created, then requests them, as on each [refresh].
 *
 * @param cityLimit how many cities are shown, the first ones of the list; null for all of them.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val cityLimit: Int?,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private val restoration = viewModelScope.launch { show(store.load()) }

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slower, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            try {
                val cities = source.cities()
                store.save(cities)
                show(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(received: List<City>) {
        val cities = received.alphabetical()
        val shown = cities.take(cityLimit ?: cities.size)
        _state.value = WeatherState(shown, citiesLeftOut = shown.size < cities.size)
    }
}
