package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class WeatherState(
    val cities: List<City> = emptyList(),
    val offersPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Shows the last cities received, until the server answers. */
    private val restoration: Job = viewModelScope.launch { show(store.load()) }

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. It replaces the request in progress, so that an older answer never wins. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            try {
                val cities = source.cities()
                show(cities)
                store.save(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        val sorted = cities.sortedByName()
        _state.value = WeatherState(edition.shown(sorted), edition.hidesSome(sorted))
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as WeatherApplication
                WeatherViewModel(application.citiesSource, application.citiesStore, application.edition)
            }
        }
    }
}
