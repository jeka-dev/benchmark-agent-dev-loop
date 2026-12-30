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
    /** The cities on screen, which may be only some of those received. */
    val cities: List<City> = emptyList(),
    val suggestPaidVersion: Boolean = false,
    val noConnection: Boolean = false,
)

class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var savedCitiesLoaded = false

    init {
        refresh()
    }

    /** Requests the cities. It replaces a request still running, so that an older answer never wins. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            // Here rather than in init: a refresh that cancels the first request still loads them.
            if (!savedCitiesLoaded) {
                show(store.load())
                savedCitiesLoaded = true
            }
            try {
                val cities = source.cities()
                show(cities)
                // Even if a refresh or the end of the screen cancels this request meanwhile.
                withContext(NonCancellable) { store.save(cities) }
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(cities: List<City>) {
        val sorted = cities.alphabetical()
        _state.value = WeatherState(edition.shown(sorted), edition.hidesSome(sorted))
    }
}
