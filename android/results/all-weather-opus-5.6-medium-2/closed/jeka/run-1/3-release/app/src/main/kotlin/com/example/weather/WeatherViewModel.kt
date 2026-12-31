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

/** [cities] are the ones to show, [moreCities] tells that the edition leaves others out. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    val moreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/** Requests the cities when created, then on each [refresh], and keeps the first [maxCities]. */
class WeatherViewModel(private val source: CitySource, private val maxCities: Int) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** The last request wins: the answer of a former one, still pending, is ignored. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            // A cancelled request can still end, with its answer or its own failure: hence ensureActive().
            try {
                val cities = source.cities().inAlphabeticalOrder()
                ensureActive()
                mutableState.value = WeatherState(cities.take(maxCities), moreCities = cities.size > maxCities)
            } catch (_: IOException) {
                ensureActive()
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
