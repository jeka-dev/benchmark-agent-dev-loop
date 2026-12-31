package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A city, as sent by the server. The fields that the app does not show, as `sky`, are ignored.
 *
 * @property temperature null when the station of the city is down
 */
@Serializable
data class City(val name: String, val temperature: Double?) {

    /** The temperature to show, null if unknown. An [Int], so that -0.4 gives 0, not -0. */
    val roundedTemperature: Int? get() = temperature?.roundToInt()
}

private val json = Json { ignoreUnknownKeys = true }

/** @throws kotlinx.serialization.SerializationException if [text] is not an array of cities */
fun parseCities(text: String): List<City> = json.decodeFromString(text)

/** The opposite of [parseCities]. */
fun formatCities(cities: List<City>): String = json.encodeToString(cities)

/** Sorts as a reader expects, whatever the case and the accents: Berlin, Évry, london, Paris. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
