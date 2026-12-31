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

/**
 * On creation, shows the last cities received, and requests the new ones.
 * Keeps them when the screen rotates.
 */
class WeatherViewModel(
    private val source: WeatherSource,
    private val store: CityStore,
    /** How many cities the edition of the app shows. */
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private val loading = viewModelScope.launch { mutableState.value = stateOf(store.load()) }
    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any, so that an old answer never overwrites a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            loading.join() // the saved cities must not overwrite the answer
            try {
                val cities = source.cities()
                store.save(cities) // before showing them: what the user saw is always kept
                mutableState.value = stateOf(cities)
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>) = WeatherState(
        cities = cities.inAlphabeticalOrder().take(maxCities),
        moreInPaidVersion = cities.size > maxCities,
    )
}
