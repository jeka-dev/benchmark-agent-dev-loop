package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city, as the server describes it. The fields that the screen does not show are left out.
 *
 * @property temperature null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature rounded to the nearest integer, as `12 °C`, or `–` when it is unknown. */
fun City.temperatureText(): String =
    if (temperature == null) "–" else "${temperature.roundToInt()} °C"

/** Alphabetical order for a reader: neither case nor accents push a name to the end of the list. */
fun List<City>.alphabetical(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
