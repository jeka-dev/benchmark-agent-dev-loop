package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(
    val name: String,
    /** Null when the station of the city is down. */
    val temperature: Double? = null,
    val sky: String? = null,
) {
    /** The temperature as shown on screen: `12 °C`, or an en dash when it is unknown. */
    val temperatureText: String
        get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"
}

/** Alphabetical order for a reader: ignores the case, and sorts `Évry` with the E. */
fun List<City>.inAlphabeticalOrder(locale: Locale = Locale.getDefault()): List<City> {
    val collator = Collator.getInstance(locale)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
