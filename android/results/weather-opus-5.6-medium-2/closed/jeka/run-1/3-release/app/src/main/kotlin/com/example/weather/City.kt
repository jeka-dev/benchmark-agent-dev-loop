package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(val name: String, val temperature: Double, val sky: String? = null)

/** The temperature rounded to the nearest integer, as `12 °C`. */
fun City.temperatureText(): String = "${temperature.roundToInt()} °C"

/** Alphabetical order for a reader: neither the case nor the accents send a city to the end. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
