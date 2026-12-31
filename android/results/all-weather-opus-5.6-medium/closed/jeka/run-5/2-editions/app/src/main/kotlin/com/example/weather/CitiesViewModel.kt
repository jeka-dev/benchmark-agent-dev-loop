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

data class CitiesState(
    val cities: List<City> = emptyList(),
    /** Whether the server has more cities than this edition shows. */
    val hasMoreCities: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Requests the cities when created, and keeps them when the screen rotates.
 *
 * @param maxCities how many cities this edition shows, the first ones in alphabetical order
 */
class CitiesViewModel(private val source: CitySource, private val maxCities: Int) : ViewModel() {

    private val mutableState = MutableStateFlow(CitiesState())
    val state: StateFlow<CitiesState> = mutableState.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an old answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.fetch().inAlphabeticalOrder()
                mutableState.value = CitiesState(cities.take(maxCities), hasMoreCities = cities.size > maxCities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }
}
