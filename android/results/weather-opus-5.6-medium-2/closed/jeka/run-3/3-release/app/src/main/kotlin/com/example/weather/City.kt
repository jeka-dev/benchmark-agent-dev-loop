package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

@Serializable
data class City(val name: String, val temperature: Double, val sky: String = "")

/** The temperature rounded to the nearest integer, as `12 °C`. */
val City.temperatureLabel: String
    get() = "${temperature.roundToInt()} °C"

/** Alphabetical order for people: accents and case don't push a city to the end of the list. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
