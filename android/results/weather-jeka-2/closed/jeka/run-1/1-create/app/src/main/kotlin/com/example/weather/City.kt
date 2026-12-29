package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(val name: String, val temperature: Double, val sky: String)

/** The temperature as shown to the user: `12 °C`. */
val City.temperatureText: String
    get() = "${temperature.roundToInt()} °C"

/** Alphabetical order for a reader: `Évry` comes between `Berlin` and `Lyon`, not after `Zurich`. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
