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
    /** Whether the edition hides some of the cities the server sent. */
    val hasHiddenCities: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(
    private val source: CitiesSource,
    private val saved: SavedCities,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var savedCitiesShown = false

    init {
        refresh()
    }

    /** Requests the cities. A request still running is dropped: only the latest one counts. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            showSavedCities()
            try {
                val cities = source.cities()
                _state.value = stateOf(cities)
                // What was received is saved even if another request starts, or the screen closes.
                withContext(NonCancellable) { saved.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    /** Once, before the first request ends: there is something to see while waiting for it. */
    private suspend fun showSavedCities() {
        if (savedCitiesShown) return
        _state.value = stateOf(saved.load())
        savedCitiesShown = true
    }

    private fun stateOf(cities: List<City>): WeatherState {
        val shown = edition.shownAmong(cities.sortedAlphabetically())
        return WeatherState(shown, hasHiddenCities = shown.size < cities.size)
    }
}
