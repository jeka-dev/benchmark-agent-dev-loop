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
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Some cities are left out by this edition. */
    val moreInPaidVersion: Boolean = false
)

/**
 * When created, shows the last cities received, and requests them again. So once per start of the screen:
 * a rotation keeps the instance.
 */
class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val maxCities: Int
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var restored = false

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: an old answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                val cities = store.load()
                restored = true
                _state.update { it.showing(cities) }
            }
            try {
                val cities = source.cities().inAlphabeticalOrder()
                _state.value = WeatherState().showing(cities)
                // Even if the screen is closed or refreshed meanwhile
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun WeatherState.showing(all: List<City>) =
        copy(cities = all.take(maxCities), moreInPaidVersion = all.size > maxCities)
}
