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
    val cities: List<City> = emptyList(),
    /** There are more cities than this edition shows. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/** @param maxCities the number of cities that this edition shows, at most. */
class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var isStoreLoaded = false

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (!isStoreLoaded) {
                store.load()?.let(::show)
                isStoreLoaded = true
            }
            try {
                val cities = source.fetch()
                // Saved first, and whatever happens to this request: what was on screen is there at the next start.
                withContext(NonCancellable) { store.save(cities) }
                ensureActive()
                show(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        _state.value = WeatherState(
            cities.inAlphabeticalOrder().take(maxCities),
            hasMoreCities = cities.size > maxCities,
        )
    }
}
