package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * The weather of a city, as the server sends it. The fields that aren't shown are ignored.
 *
 * The temperature is null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature as shown on screen, such as `12 °C`, or `–` when it is unknown. */
val City.temperatureText: String
    get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** In the alphabetical order of the user's language: "Évry" is between "Dijon" and "Lyon". */
fun List<City>.sortedByName(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
