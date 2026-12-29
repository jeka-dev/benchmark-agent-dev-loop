package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The number of cities that the free edition shows. */
private const val FREE_CITIES = 3

data class WeatherState(
    val cities: List<City> = emptyList(),
    /** Whether the free edition leaves cities out of [cities]. */
    val moreInPaid: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Requests the cities once when created, then on each [refresh].
 *
 * @param allCities whether to show all the cities, as the paid edition does, or only the first ones.
 */
class WeatherViewModel(
    private val source: CitiesSource,
    private val allCities: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slower, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().alphabetical()
                val shown = if (allCities) cities else cities.take(FREE_CITIES)
                _state.value = WeatherState(shown, moreInPaid = shown.size < cities.size)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { WeatherViewModel(CitiesClient(), BuildConfig.ALL_CITIES) }
        }
    }
}
