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

/** What is on screen. */
data class WeatherState(
    val cities: List<City> = emptyList(),
    /** The edition of the app hides some cities, that the paid version shows. */
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

/** Requests the cities on creation, and keeps them when the screen rotates. */
class WeatherViewModel(
    private val source: WeatherSource,
    /** How many cities the edition of the app shows. */
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an old answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().inAlphabeticalOrder()
                mutableState.value = WeatherState(
                    cities = cities.take(maxCities),
                    moreInPaidVersion = cities.size > maxCities,
                )
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
