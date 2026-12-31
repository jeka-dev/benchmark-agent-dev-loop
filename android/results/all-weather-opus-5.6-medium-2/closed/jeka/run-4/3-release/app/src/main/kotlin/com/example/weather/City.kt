package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

/** The weather of a city, as the server sends it. */
@Serializable
data class City(val name: String, val temperature: Double, val sky: String? = null) {

    /** The temperature rounded to the nearest integer, as `12 °C`. */
    val temperatureText: String get() = "${temperature.roundToInt()} °C"
}

/** Alphabetical order for a reader: neither case nor accents send a city to the end of the list. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
