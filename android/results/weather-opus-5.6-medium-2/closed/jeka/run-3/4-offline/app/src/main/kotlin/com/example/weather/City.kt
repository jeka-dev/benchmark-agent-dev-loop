package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

/** @property temperature null when the station of the city is down. */
@Serializable
data class City(val name: String, val temperature: Double? = null, val sky: String = "")

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
val City.temperatureLabel: String
    get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for people: accents and case don't push a city to the end of the list. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
