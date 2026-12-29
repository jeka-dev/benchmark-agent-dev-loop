package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator

@Serializable
data class City(val name: String, val temperature: Double) {

    /** The temperature rounded to the nearest integer, as `12 °C`. */
    val temperatureText: String
        get() = "${Math.round(temperature)} °C"
}

/** Sorts as a reader expects: neither case nor accents send a city to the end of the list. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
