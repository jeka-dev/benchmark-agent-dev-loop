package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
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

class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Shows the cities of the last time, while the first request runs. */
    private val restoration: Job = viewModelScope.launch { _state.value = stateOf(store.load()) }

    private var request: Job? = null

    init {
        refresh()
    }

    /** Only the last request counts: a former one, still running, is cancelled. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join() // So that the former cities never replace the new ones
            try {
                val cities = source.fetch()
                store.save(cities) // Before showing them: what has been on screen is never lost
                ensureActive()
                _state.value = stateOf(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) =
        WeatherState(cities.alphabetical().take(maxCities), moreInPaidVersion = cities.size > maxCities)
}
