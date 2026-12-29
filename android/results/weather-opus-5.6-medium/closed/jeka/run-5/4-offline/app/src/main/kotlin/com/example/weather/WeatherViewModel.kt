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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class WeatherState(
    val cities: List<City> = emptyList(),
    val noConnection: Boolean = false,
    /** Some cities are only in the paid edition. */
    val moreInPaid: Boolean = false,
)

class WeatherViewModel(
    private val source: CitySource,
    private val store: CityStore,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null
    private var restored = false
    private val saving = Mutex()

    init {
        refresh()
    }

    /** Requests the cities. A request still running is dropped, so that an old answer never replaces a newer one. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restore()
            try {
                val cities = source.cities()
                _state.value = stateOf(cities)
                save(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    /** Shows the last cities received before this start, while the first request runs. */
    private suspend fun restore() {
        if (restored) return
        val cities = store.load()
        restored = true
        _state.value = stateOf(cities)
    }

    /** Completes even if a refresh or the end of the screen cancels the request, and in the order of the answers. */
    private suspend fun save(cities: List<City>) = withContext(NonCancellable) {
        saving.withLock { store.save(cities) }
    }

    private fun stateOf(cities: List<City>): WeatherState {
        val sorted = cities.alphabetical()
        return WeatherState(edition.visible(sorted), moreInPaid = edition.hidesSome(sorted))
    }
}
