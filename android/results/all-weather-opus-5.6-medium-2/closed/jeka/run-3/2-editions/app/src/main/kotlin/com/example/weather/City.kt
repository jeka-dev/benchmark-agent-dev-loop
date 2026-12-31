package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

/** A city, as sent by the server. The fields that are not shown, as `sky`, are ignored. */
@Serializable
data class City(val name: String, val temperature: Double)

/** The temperature as shown on screen: `12 °C`. */
fun City.temperatureText(): String = "${temperature.roundToInt()} °C"

/** Alphabetical order for a reader: regardless of the case, and with É next to E. */
fun List<City>.sortedAlphabetically(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
