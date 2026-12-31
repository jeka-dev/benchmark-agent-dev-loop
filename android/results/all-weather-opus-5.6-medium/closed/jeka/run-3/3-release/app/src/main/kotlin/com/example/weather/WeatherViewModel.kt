package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** [cities] are those to show, and [moreInPaidVersion] tells that the edition leaves some out. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(private val source: CitiesSource, private val maxCities: Int) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Only the last request counts: a former one, still running, is cancelled. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.fetch().alphabetical()
                _state.value = WeatherState(cities.take(maxCities), moreInPaidVersion = cities.size > maxCities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
