package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** A city, as the server describes it. The fields the app doesn't show are ignored. */
@Serializable
data class City(val name: String, val temperature: Double) {

    /** The temperature rounded to the nearest integer, as `12 °C`. */
    val temperatureText: String get() = "${temperature.roundToInt()} °C"
}

/** Alphabetical order for a reader: `Évry` comes between `Dijon` and `Paris`, whatever the case. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
