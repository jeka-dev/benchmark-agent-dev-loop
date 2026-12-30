package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city, as the server describes it. The fields the app does not show are ignored.
 *
 * @property temperature null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double? = null) {

    /** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when unknown. */
    val temperatureText: String get() = temperature?.let { "${it.roundToInt()} °C" } ?: "\u2013"
}

/** Alphabetical order for a reader: `Évry` comes between `Dijon` and `Paris`, whatever the case. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
