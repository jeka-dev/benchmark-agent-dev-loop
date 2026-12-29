package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The number of cities that the free edition shows. */
private const val FREE_CITIES = 3

data class WeatherState(
    val cities: List<City> = emptyList(),
    /** Whether the free edition leaves cities out of [cities]. */
    val moreInPaid: Boolean = false,
    val noConnection: Boolean = false,
)

/**
 * Shows the cities of the last time, and requests them once when created, then on each [refresh].
 *
 * @param allCities whether to show all the cities, as the paid edition does, or only the first ones.
 */
class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val allCities: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var restored = false

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slower, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                val last = store.load()
                restored = true
                _state.value = stateOf(last)
            }
            try {
                val cities = source.cities()
                _state.value = stateOf(cities)
                // To the end, even if a refresh or the end of the screen cancels this request.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<City>): WeatherState {
        val sorted = cities.alphabetical()
        val shown = if (allCities) sorted else sorted.take(FREE_CITIES)
        return WeatherState(shown, moreInPaid = shown.size < sorted.size)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val filesDir = checkNotNull(this[APPLICATION_KEY]).filesDir
                val store = FileCitiesStore(File(filesDir, "cities.json"))
                WeatherViewModel(CitiesClient(), store, BuildConfig.ALL_CITIES)
            }
        }
    }
}
