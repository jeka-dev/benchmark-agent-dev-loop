package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Whether the edition holds back some of the cities. */
    val moreCities: Boolean = false,
)

class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    /** How many cities to show, or null for all of them. */
    private val cityLimit: Int?,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var restored = false

    init {
        refresh()
    }

    fun refresh() {
        // Only the latest request counts: a slow, older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            if (!restored) {
                store.load()?.let(::show)
                restored = true
            }
            try {
                val cities = source.cities()
                show(cities)
                // Another refresh must not prevent the cities on screen from being saved.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        val sorted = cities.sortedAlphabetically()
        val shown = if (cityLimit == null) sorted else sorted.take(cityLimit)
        _state.value = WeatherState(shown, moreCities = shown.size < sorted.size)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                val store = FileCitiesStore(File(application.filesDir, "cities.json"))
                WeatherViewModel(CitiesClient(), store, CITY_LIMIT)
            }
        }
    }
}
