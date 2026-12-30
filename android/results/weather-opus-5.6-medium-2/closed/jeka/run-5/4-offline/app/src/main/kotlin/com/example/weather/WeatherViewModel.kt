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
    /** Whether the edition hides some cities. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/** @param maxCities how many cities the edition shows. */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null
    private var restored = false

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: a late answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                val cities = store.load()
                restored = true
                show(cities)
            }
            try {
                val cities = source.fetch()
                ensureActive() // a replaced request has no effect, here and below
                show(cities)
                // All of them, and even if the screen is closed or refreshed meanwhile.
                withContext(NonCancellable) { store.save(cities) }
            } catch (e: IOException) {
                ensureActive()
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        mutableState.value = WeatherState(
            cities.inAlphabeticalOrder().take(maxCities),
            hasMoreCities = cities.size > maxCities,
        )
    }
}
