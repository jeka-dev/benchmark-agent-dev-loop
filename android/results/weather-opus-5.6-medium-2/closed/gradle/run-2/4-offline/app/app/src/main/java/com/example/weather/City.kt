package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** @property temperature null when the station of the city is down. */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature as shown on screen: `12 °C`, or `–` when it is unknown. */
fun City.temperatureText(): String = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for a reader: neither case nor accents send a name to the end. */
fun List<City>.alphabetical(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
