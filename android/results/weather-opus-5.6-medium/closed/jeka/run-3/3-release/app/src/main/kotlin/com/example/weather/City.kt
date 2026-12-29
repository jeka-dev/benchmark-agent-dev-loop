package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(val name: String, val temperature: Double, val sky: String = "")

/** The temperature rounded to the nearest integer, as `12 °C`. */
fun City.temperatureText(): String = "${temperature.roundToInt()} °C"

/** Alphabetical order as a reader expects it: neither case nor accents push a name to the end. */
fun List<City>.sortedByName(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
