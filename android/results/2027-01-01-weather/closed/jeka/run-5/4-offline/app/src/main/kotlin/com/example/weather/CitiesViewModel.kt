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

/** What the screen shows. [hasMore] tells that the edition hides some cities. */
data class CitiesState(
    val cities: List<City> = emptyList(),
    val hasMore: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * When created, shows the last cities received, then requests them. Keeps the first [maxCities].
 * Survives the rotation of the screen.
 */
class CitiesViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(CitiesState())
    val state: StateFlow<CitiesState> = _state.asStateFlow()

    private var storeLoaded = false
    private var request: Job? = null

    init {
        refresh()
    }

    /** Only the last request counts: a slow former one can't overwrite its result. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!storeLoaded) {
                _state.value = stateOf(store.load())
                storeLoaded = true
            }
            try {
                val cities = source.fetch()
                _state.value = stateOf(cities)
                // What was shown is saved, even if the screen is closed or refreshed meanwhile
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) =
        CitiesState(cities.inAlphabeticalOrder().take(maxCities), hasMore = cities.size > maxCities)
}
