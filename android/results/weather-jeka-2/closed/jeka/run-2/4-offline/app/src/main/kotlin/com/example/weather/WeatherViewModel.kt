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
    val noConnection: Boolean = false,
    /** Some cities are not shown, because of the limit of this edition. */
    val hasMoreCities: Boolean = false,
)

/** @param maxCities how many cities this edition shows, at most. */
class WeatherViewModel(
    private val repository: CityRepository,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var savedCitiesShown = false

    init {
        refresh()
    }

    /** Requests the cities. The latest request wins: it cancels the one still running. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!savedCitiesShown) {
                show(store.load())
                savedCitiesShown = true
            }
            try {
                val cities = repository.cities()
                show(cities)
                // What is shown is saved, even if the screen is closed or refreshed meanwhile
                withContext(NonCancellable) { store.save(cities) }
            } catch (e: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        _state.value = WeatherState(
            cities.sortedByName().take(maxCities),
            hasMoreCities = cities.size > maxCities,
        )
    }
}
