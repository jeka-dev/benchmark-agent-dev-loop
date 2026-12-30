package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CitiesState(
    val cities: List<City> = emptyList(),
    /** Whether the server has more cities than this edition shows. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the last cities received and requests them again when created, and keeps them when the screen rotates.
 *
 * @param maxCities how many cities this edition shows, the first ones in alphabetical order
 */
class CitiesViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(CitiesState())
    val state: StateFlow<CitiesState> = mutableState.asStateFlow()

    private var request: Job? = null
    private var isRestored = false

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an old answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restore()
            try {
                val cities = source.fetch()
                mutableState.value = stateOf(cities)
                // Even if another request replaces this one: these cities are on screen
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    /** Shows the cities of the last time, until the first answer. */
    private suspend fun restore() {
        if (isRestored) return
        val cities = store.load()
        isRestored = true
        mutableState.value = stateOf(cities)
    }

    private fun stateOf(cities: List<City>) = CitiesState(
        cities = cities.inAlphabeticalOrder().take(maxCities),
        hasMoreCities = cities.size > maxCities,
    )
}
