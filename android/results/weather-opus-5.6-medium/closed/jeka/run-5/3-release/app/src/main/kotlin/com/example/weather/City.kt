package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(val name: String, val temperature: Double)

/** The temperature rounded to the nearest integer, as `12 °C`. */
fun City.temperatureText(): String = "${temperature.roundToInt()} °C"

/** Alphabetical order for a reader: neither case nor accents send a name to the end of the list. */
fun List<City>.alphabetical(): List<City> {
    val collator = Collator.getInstance(Locale.ENGLISH)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
