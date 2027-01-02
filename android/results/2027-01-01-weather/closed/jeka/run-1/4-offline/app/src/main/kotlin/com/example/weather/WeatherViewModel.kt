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

/** [cities] are those to show. [hasMoreCities] tells that the edition hides some others. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Requests the cities when created, then on each [refresh]. Until the first answer, shows those of the [store].
 * Shows the first [maxCities] at most.
 */
class WeatherViewModel(
    private val api: WeatherApi,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var storeLoaded = false
    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow former one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            // Here, and not in init: a refresh may cancel the first request before the end of the loading
            if (!storeLoaded) {
                show(store.load())
                storeLoaded = true
            }
            try {
                val cities = api.cities()
                show(cities)
                store.save(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        _state.value = WeatherState(cities.sortedByName().take(maxCities), hasMoreCities = cities.size > maxCities)
    }
}
