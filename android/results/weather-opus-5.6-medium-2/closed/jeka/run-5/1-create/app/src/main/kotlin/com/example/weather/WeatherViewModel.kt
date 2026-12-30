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

data class WeatherState(val cities: List<City> = emptyList(), val noConnection: Boolean = false)

class WeatherViewModel(private val source: CitySource) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: a late answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.fetch().inAlphabeticalOrder()
                ensureActive() // a replaced request has no effect, here and below
                mutableState.value = WeatherState(cities)
            } catch (e: IOException) {
                ensureActive()
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
