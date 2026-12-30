package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

/** [temperature] is null when the station of the city is down. */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature as shown on screen: rounded to the nearest integer, as `12 °C`, or an en dash when unknown. */
fun City.temperatureText(): String = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for a reader: neither the case nor the accents send a city to the end. */
fun List<City>.alphabetical(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
