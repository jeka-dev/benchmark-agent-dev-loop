package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A city, as sent by the server. The fields the app does not show, as `sky`, are ignored. */
@Serializable
data class City(val name: String, val temperature: Double) {

    /** The temperature rounded to the nearest integer, as `12 °C`. */
    val temperatureText: String get() = "${temperature.roundToInt()} °C"
}

private val json = Json { ignoreUnknownKeys = true }

/** @throws kotlinx.serialization.SerializationException if [text] is not a JSON array of cities */
fun parseCities(text: String): List<City> = json.decodeFromString(text)

/** Sorts as a reader expects: `Évreux` is next to `Evry`, not after `Zurich`, and case doesn't matter. */
fun List<City>.sortedAlphabetically(locale: Locale = Locale.getDefault()): List<City> {
    val collator = Collator.getInstance(locale)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
