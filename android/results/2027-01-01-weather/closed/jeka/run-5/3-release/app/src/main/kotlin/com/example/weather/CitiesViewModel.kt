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

/** What the screen shows. [hasMore] tells that the edition hides some cities. */
data class CitiesState(
    val cities: List<City> = emptyList(),
    val hasMore: Boolean = false,
    val noConnection: Boolean = false,
)

/** Requests the cities when created, and keeps the first [maxCities]. Survives the rotation of the screen. */
class CitiesViewModel(private val source: CitySource, private val maxCities: Int) : ViewModel() {

    private val _state = MutableStateFlow(CitiesState())
    val state: StateFlow<CitiesState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Only the last request counts: a slow former one can't overwrite its result. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.fetch().inAlphabeticalOrder()
                _state.value = CitiesState(cities.take(maxCities), hasMore = cities.size > maxCities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }
}
