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

/** @property moreCities whether the server has more cities than the edition shows. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val moreCities: Boolean = false,
    val noConnection: Boolean = false
)

/**
 * Shows the last cities received, and requests them when created, then at each [refresh].
 *
 * @param maxCities the number of cities the edition shows, the first ones in alphabetical order.
 */
class WeatherViewModel(
    private val api: WeatherApi,
    private val store: CityStore,
    private val maxCities: Int
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var restored = false

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a former one, slower, must not overwrite its result
        request?.cancel()
        request = viewModelScope.launch {
            // Here, for a refresh that cancels the first request not to lose the cities
            if (!restored) {
                show(store.load())
                restored = true
            }
            try {
                val cities = api.cities()
                store.save(cities)
                show(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        _state.value = WeatherState(
            cities.inAlphabeticalOrder().take(maxCities), moreCities = cities.size > maxCities
        )
    }
}
