package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.IOException
import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A line of the list, as shown. */
data class CityItem(val name: String, val temperature: String)

data class WeatherState(
    val cities: List<CityItem> = emptyList(),
    val noConnection: Boolean = false,
    /** Whether cities are left out, that the paid version would show. */
    val suggestPaid: Boolean = false,
)

/** The number of cities that the free edition shows. */
private const val FREE_CITIES = 3

class WeatherViewModel(
    private val source: CitiesSource,
    private val paid: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. A request still running is dropped, so that the last one wins. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                _state.value = stateOf(source.cities().toItems())
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
            }
        }
    }

    private fun stateOf(cities: List<CityItem>) =
        if (paid) {
            WeatherState(cities)
        } else {
            WeatherState(cities.take(FREE_CITIES), suggestPaid = cities.size > FREE_CITIES)
        }

    companion object {
        val Factory = viewModelFactory {
            initializer { WeatherViewModel(HttpCitiesSource(), BuildConfig.PAID) }
        }
    }
}

/** In the alphabetical order of the user's language: neither case nor accents set names apart. */
private fun List<City>.toItems(): List<CityItem> =
    sortedWith(compareBy(Collator.getInstance()) { it.name })
        .map { CityItem(it.name, formatTemperature(it.temperature)) }

internal fun formatTemperature(celsius: Double): String = "${celsius.roundToInt()} °C"
