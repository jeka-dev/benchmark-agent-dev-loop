package com.example.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Collator
import kotlin.math.roundToInt

/**
 * A city as the server describes it. The other fields of the answer are not shown, so they are ignored.
 *
 * @property temperature `null` when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?) {

    /** The temperature rounded to the nearest integer, or `null` when it is unknown. */
    val roundedTemperature: Int? get() = temperature?.roundToInt()
}

/** Reads and writes the cities, from the server and in the file that keeps them. */
internal val cityJson = Json { ignoreUnknownKeys = true }

/** Sorts as a dictionary of the user's language does: neither case nor accents separate the letters. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
