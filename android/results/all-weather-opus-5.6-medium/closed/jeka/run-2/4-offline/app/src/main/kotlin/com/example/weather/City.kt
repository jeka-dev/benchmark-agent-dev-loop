package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** @param temperature null when the station of the city is down. */
@Serializable
data class City(val name: String, val temperature: Double?, val sky: String = "")

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
val City.temperatureText: String
    get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for a reader: neither the case nor the accents move a city away, as Évry or Århus. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
