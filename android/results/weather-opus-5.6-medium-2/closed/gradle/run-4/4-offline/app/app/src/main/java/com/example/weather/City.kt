package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city as the server sends it. The other fields of the answer, as `sky`, are not shown.
 *
 * @property temperature null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?)

/** The temperature as it is shown: `12 °C`, or an en dash when it is not known. */
val City.temperatureText: String
    get() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"

/** Alphabetical for a reader: neither the case nor the accents push a name to the end. */
fun List<City>.alphabetical(collator: Collator = Collator.getInstance()): List<City> =
    sortedWith(compareBy(collator) { it.name })
