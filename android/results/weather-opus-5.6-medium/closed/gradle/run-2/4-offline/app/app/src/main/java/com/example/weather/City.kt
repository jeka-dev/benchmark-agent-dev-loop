package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

@Serializable
data class City(
    val name: String,
    /** Null when the station of the city is down. */
    val temperature: Double? = null,
    val sky: String? = null,
)

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
fun City.temperatureText(): String = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for a reader: neither case nor accents push a name to the end of the list. */
fun List<City>.sortedAlphabetically(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
