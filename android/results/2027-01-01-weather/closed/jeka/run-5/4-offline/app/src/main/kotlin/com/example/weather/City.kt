package com.example.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Collator
import kotlin.math.roundToInt

/**
 * The weather of a city, as the server sends it. The fields the screen doesn't show are ignored.
 * The [temperature] is null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?) {

    /** The temperature rounded to the nearest integer, as `12 °C`, or `–` if it is unknown. */
    val temperatureText: String get() = if (temperature == null) "–" else "${temperature.roundToInt()} °C"
}

private val json = Json { ignoreUnknownKeys = true }

/** Reads the answer of the server. Throws an [IllegalArgumentException] if it is not a list of cities. */
fun parseCities(body: String): List<City> = json.decodeFromString(body)

/** The reverse of [parseCities]. */
fun List<City>.toJson(): String = json.encodeToString(this)

/** Alphabetical order for a reader: neither the case nor the accents send a city to the end of the list. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
