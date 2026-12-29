package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city as the server describes it. The other fields of the answer are ignored.
 *
 * The temperature is null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
fun City.temperatureText(): String = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** In the alphabetical order of the user's language: case and accents do not set names apart. */
fun List<City>.sortedAlphabetically(collator: Collator = Collator.getInstance()): List<City> =
    sortedWith { a, b -> collator.compare(a.name, b.name) }
