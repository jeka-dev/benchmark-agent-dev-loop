package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city as the server describes it. The other fields of the answer are ignored.
 *
 * @property temperature null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
fun City.temperatureText(): String =
    if (temperature == null) "–" else "${temperature.roundToInt()} °C"

/** Sorts as a reader of [locale] expects: case and accents do not push a name to the end. */
fun List<City>.alphabetical(locale: Locale = Locale.getDefault()): List<City> {
    val collator = Collator.getInstance(locale)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
