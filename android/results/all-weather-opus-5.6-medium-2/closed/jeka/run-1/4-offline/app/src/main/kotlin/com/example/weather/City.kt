package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city, as sent by the server. The fields that the screen does not show are ignored.
 * The temperature is null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?) {

    val temperatureText: String
        get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"
}

/** Alphabetical order for a reader: neither the case nor the accents send a city to the end. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
