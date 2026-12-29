package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherState(
    /** The cities to show, in order. */
    val cities: List<City> = emptyList(),
    /** Whether there are more cities, which only the paid edition shows. */
    val moreInPaid: Boolean = false,
    val noConnection: Boolean = false,
)

/** Requests the cities when it is created, then each time [refresh] is called. */
class WeatherViewModel(
    private val source: CitiesSource,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: an older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val cities = source.cities().sortedAlphabetically()
                _state.value = WeatherState(
                    cities = edition.shown(cities),
                    moreInPaid = edition.hidesSome(cities),
                )
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { WeatherViewModel(CitiesClient(), BuildConfig.EDITION) }
        }
    }
}
