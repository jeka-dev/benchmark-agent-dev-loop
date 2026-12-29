package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A city, as sent by the server. The fields the app does not show, as `sky`, are ignored.
 *
 * @property temperature null when the station of the city is down
 */
@Serializable
data class City(val name: String, val temperature: Double?) {

    /** The temperature rounded to the nearest integer, as `12 °C`, or `–` if it is unknown. */
    val temperatureText: String get() = if (temperature == null) "–" else "${temperature.roundToInt()} °C"
}

private val json = Json { ignoreUnknownKeys = true }

/** @throws kotlinx.serialization.SerializationException if [text] is not a JSON array of cities */
fun parseCities(text: String): List<City> = json.decodeFromString(text)

/** The reverse of [parseCities]. */
fun List<City>.toJson(): String = json.encodeToString(this)

/** Sorts as a reader expects: `Évreux` is next to `Evry`, not after `Zurich`, and case doesn't matter. */
fun List<City>.sortedAlphabetically(locale: Locale = Locale.getDefault()): List<City> {
    val collator = Collator.getInstance(locale)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
