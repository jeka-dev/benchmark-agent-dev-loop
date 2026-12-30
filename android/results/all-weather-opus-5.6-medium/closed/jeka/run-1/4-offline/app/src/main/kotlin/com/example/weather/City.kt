package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * A city, as sent by the server. The fields the app doesn't show are ignored.
 * The temperature is null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?) {

    /** The temperature rounded to the nearest integer, as `12 °C`, or `–` when it is unknown. */
    val temperatureText: String
        get() = if (temperature == null) "–" else "${temperature.roundToInt()} °C"
}

/** Alphabetical order for a reader: neither case nor accents send a city to the end of the list. */
fun List<City>.alphabetical(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
