package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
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

/**
 * Shows the last cities received, if any, and requests them when it is created, then each time
 * [refresh] is called.
 */
class WeatherViewModel(
    private val source: CitiesSource,
    private val store: CitiesStore,
    private val edition: Edition,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private val restoration = viewModelScope.launch { show(store.load()) }
    private var request: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        // Only the last request counts: an older one must not overwrite its result.
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            try {
                val cities = source.cities()
                store.save(cities)
                ensureActive()
                show(cities)
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun show(received: List<City>) {
        val cities = received.sortedAlphabetically()
        _state.value = WeatherState(
            cities = edition.shown(cities),
            moreInPaid = edition.hidesSome(cities),
        )
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val directory = checkNotNull(this[APPLICATION_KEY]).filesDir
                WeatherViewModel(
                    CitiesClient(),
                    FileCitiesStore(File(directory, "cities.json")),
                    BuildConfig.EDITION,
                )
            }
        }
    }
}
