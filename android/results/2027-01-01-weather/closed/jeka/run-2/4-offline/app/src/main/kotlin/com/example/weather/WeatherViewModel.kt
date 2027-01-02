package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WeatherState(
    /** The cities to show, in order. */
    val cities: List<City> = emptyList(),
    /** True when this edition leaves some cities out. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/** Shows the last cities received, and requests them again when created, then at each [refresh]. */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private val restoration = viewModelScope.launch { _state.value = stateOf(store.load()) }
    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow, older answer must not replace a newer one.
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join() // The stored cities must not replace the answer
            try {
                val cities = source.fetch()
                _state.value = stateOf(cities)
                // What was shown is saved, even if another request starts or the screen is closed.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                ensureActive()
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.inAlphabeticalOrder().take(maxCities),
        hasMoreCities = cities.size > maxCities,
    )
}
