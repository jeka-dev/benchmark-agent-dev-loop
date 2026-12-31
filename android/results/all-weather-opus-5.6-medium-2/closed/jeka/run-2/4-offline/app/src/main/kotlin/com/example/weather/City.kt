package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** What the server knows of a city: [temperature] is `null` when its station is down. */
@Serializable
data class City(val name: String, val temperature: Double? = null, val sky: String? = null) {

    /** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
    val temperatureText: String get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"
}

/** Alphabetical order of the user's language: "Évreux" is among the E, not after "Zurich". */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
