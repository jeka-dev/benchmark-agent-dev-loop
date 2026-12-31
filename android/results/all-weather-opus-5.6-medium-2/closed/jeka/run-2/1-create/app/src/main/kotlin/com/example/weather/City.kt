package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(val name: String, val temperature: Double, val sky: String = "") {

    /** The temperature rounded to the nearest integer, as `12 °C`. */
    val temperatureText: String get() = "${temperature.roundToInt()} °C"
}

/** Alphabetical order of the user's language: "Évreux" is among the E, not after "Zurich". */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
