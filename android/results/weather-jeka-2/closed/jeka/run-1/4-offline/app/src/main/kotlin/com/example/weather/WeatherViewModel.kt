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

data class WeatherState(
    val cities: List<City> = emptyList(),
    /** Some cities are left out, as this edition is limited. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Requests the cities when created, so once per start of the screen, and not at each rotation.
 * Until they are received, shows the last ones, kept from the previous start.
 * Shows only the first [maxCities] ones: the limit of the edition.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    private val restoring = viewModelScope.launch {
        mutableState.value = stateOf(store.load())
    }

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: a slow former one must not overwrite its result
        request?.cancel()
        request = viewModelScope.launch {
            val cities = try {
                source.cities()
            } catch (_: IOException) {
                restoring.join()
                mutableState.update { it.copy(noConnection = true) }
                return@launch
            }
            restoring.join()
            mutableState.value = stateOf(cities)
            // Goes to its end, even if the screen is closed meanwhile
            withContext(NonCancellable) { store.save(cities) }
        }
    }

    private fun stateOf(cities: List<City>) =
        WeatherState(cities.inAlphabeticalOrder().take(maxCities), hasMoreCities = cities.size > maxCities)
}
