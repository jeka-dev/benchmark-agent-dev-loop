package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** The [temperature] is null when the station of the city is down. */
@Serializable
data class City(val name: String, val temperature: Double?)

val City.temperatureText: String
    get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Sorts as a dictionary of [locale] does: neither the case nor the accents send a name to the end. */
fun List<City>.alphabetical(locale: Locale = Locale.getDefault()): List<City> {
    val collator = Collator.getInstance(locale)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
