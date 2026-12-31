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

/** What the screen shows. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** True when the edition hides some of the cities. */
    val hasMoreCities: Boolean = false,
)

/** @param maxCities how many cities the edition shows, at most. */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int = BuildConfig.MAX_CITIES,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Shows the last cities received, until the server answers. */
    private val restoring = viewModelScope.launch { _state.value = shown(store.load()) }

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. Only the last request counts: a former one, still running, is dropped. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoring.join()
            try {
                val cities = source.cities()
                ensureActive()
                _state.value = shown(cities)
                // What is on screen is saved, even if the screen is closed or refreshed meanwhile.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                ensureActive()
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun shown(cities: List<City>) =
        WeatherState(cities.alphabetical().take(maxCities), hasMoreCities = cities.size > maxCities)
}
