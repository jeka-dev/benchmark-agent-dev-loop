package com.example.weather

import kotlinx.serialization.Serializable
import java.text.Collator
import kotlin.math.roundToInt

/** A city as the server describes it. The other fields of the answer are not shown, so they are ignored. */
@Serializable
data class City(val name: String, val temperature: Double) {

    /** The temperature rounded to the nearest integer. */
    val roundedTemperature: Int get() = temperature.roundToInt()
}

/** Sorts as a dictionary of the user's language does: neither case nor accents separate the letters. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
