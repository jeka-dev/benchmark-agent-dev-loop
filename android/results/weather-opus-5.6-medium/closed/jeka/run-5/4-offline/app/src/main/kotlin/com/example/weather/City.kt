package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(
    val name: String,
    /** `null` when the station of the city is down. */
    val temperature: Double? = null,
)

/** The temperature rounded to the nearest integer, as `12 °C`, or an en dash when it is unknown. */
fun City.temperatureText(): String = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical order for a reader: neither case nor accents send a name to the end of the list. */
fun List<City>.alphabetical(): List<City> {
    val collator = Collator.getInstance(Locale.ENGLISH)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
