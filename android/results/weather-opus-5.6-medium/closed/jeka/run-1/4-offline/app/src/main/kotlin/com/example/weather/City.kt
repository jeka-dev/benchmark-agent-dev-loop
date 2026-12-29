package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

/**
 * A city, as sent by the server. The fields that the app does not show are ignored.
 *
 * @property temperature null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double? = null)

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
fun City.temperatureText(): String = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for a reader: neither case nor accents send a city to the end of the list. */
fun List<City>.sortedByName(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
