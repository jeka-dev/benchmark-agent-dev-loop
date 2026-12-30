package com.example.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File
import java.io.IOException
import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private val store: CitiesStore,
    private val paid: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Shows the cities of the last time, until the server answers. */
    private val restoration = viewModelScope.launch {
        _state.value = stateOf(store.load())
    }

    private var request: Job? = null

    init {
        refresh()
    }

    /** Requests the cities. A request still running is dropped, so that the last one wins. */
    fun refresh() {
        request?.cancel()
        request = viewModelScope.launch {
            restoration.join()
            val cities = try {
                source.cities()
            } catch (_: IOException) {
                _state.update { it.copy(noConnection = true) }
                return@launch
            }
            _state.value = stateOf(cities)
            // Whatever is shown is kept, even when the screen is closed at once.
            withContext(NonCancellable) { store.save(cities) }
        }
    }

    private fun stateOf(cities: List<City>): WeatherState {
        val items = cities.toItems()
        return if (paid) {
            WeatherState(items)
        } else {
            WeatherState(items.take(FREE_CITIES), suggestPaid = items.size > FREE_CITIES)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val filesDir = checkNotNull(this[APPLICATION_KEY]).filesDir
                WeatherViewModel(
                    HttpCitiesSource(),
                    FileCitiesStore(File(filesDir, "cities.json")),
                    BuildConfig.PAID,
                )
            }
        }
    }
}

/** In the alphabetical order of the user's language: neither case nor accents set names apart. */
private fun List<City>.toItems(): List<CityItem> =
    sortedWith(compareBy(Collator.getInstance()) { it.name })
        .map { CityItem(it.name, formatTemperature(it.temperature)) }

/** An en dash stands for an unknown temperature. */
internal fun formatTemperature(celsius: Double?): String =
    if (celsius == null) "–" else "${celsius.roundToInt()} °C"
