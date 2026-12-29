package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
    /** Whether there are cities that this edition doesn't show. */
    val moreInPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var savedCitiesLoaded = false

    init {
        refresh()
    }

    /** Requests the cities. It replaces the request in progress, so that the last one wins. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            if (!savedCitiesLoaded) {
                show(store.load())
                savedCitiesLoaded = true
            }
            try {
                val cities = source.cities()
                show(cities)
                // Once shown, they are saved even if another request replaces this one.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        val visible = edition.visible(cities.sortedByName())
        _state.value = WeatherState(visible, moreInPaidVersion = visible.size < cities.size)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as WeatherApplication
                WeatherViewModel(application.citySource, application.cityStore, BuildConfig.EDITION)
            }
        }
    }
}
