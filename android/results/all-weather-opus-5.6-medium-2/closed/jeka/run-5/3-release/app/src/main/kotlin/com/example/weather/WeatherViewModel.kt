package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    private val maxCities: Int = BuildConfig.MAX_CITIES,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. Only the last request counts: a former one, still running, is dropped. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().alphabetical()
                _state.value = WeatherState(cities.take(maxCities), hasMoreCities = cities.size > maxCities)
            } catch (_: IOException) {
                ensureActive()
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
