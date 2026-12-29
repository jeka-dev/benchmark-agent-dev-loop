package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(
    val name: String,
    /** Null when the station of the city is down. */
    val temperature: Double? = null,
    val sky: String? = null,
)

/** The temperature as shown to the user: `12 °C`, or an en dash when it is unknown. */
val City.temperatureText: String
    get() = temperature?.let { "${it.roundToInt()} °C" } ?: "\u2013"

/** Alphabetical order for a reader: `Évry` comes between `Berlin` and `Lyon`, not after `Zurich`. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
