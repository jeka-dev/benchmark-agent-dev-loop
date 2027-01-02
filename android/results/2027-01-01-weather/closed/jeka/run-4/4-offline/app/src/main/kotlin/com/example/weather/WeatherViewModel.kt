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
    /** Some cities are left out: they are only in the paid version. */
    val moreInPaidVersion: Boolean = false,
)

/**
 * When created, shows the last cities received and requests the new ones. Keeps them when the activity is recreated,
 * as on a rotation.
 */
class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val maxCities: Int,
) : ViewModel() {

    private val mutableState = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = mutableState.asStateFlow()

    private val loading: Job = viewModelScope.launch { show(store.load()) }
    private var request: Job? = null

    init {
        refresh()
    }

    /** Replaces the request in progress, if any: a late answer never overrides a more recent one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            // So that the saved cities never override the answer
            loading.join()
            try {
                val cities = source.cities()
                show(cities)
                // Even if the screen is closed or refreshed meanwhile
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                mutableState.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        mutableState.value = WeatherState(
            cities = cities.alphabetical().take(maxCities),
            moreInPaidVersion = cities.size > maxCities,
        )
    }
}
