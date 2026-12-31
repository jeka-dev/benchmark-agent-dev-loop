package com.example.weather

import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class City(
    val name: String,
    /** Null when the station of the city is down. */
    val temperature: Double?,
) {

    /** The temperature as shown on screen, as `12 °C`, or `–` when it is unknown. */
    val temperatureLabel: String
        get() = if (temperature == null) "–" else "${temperature.roundToInt()} °C"
}

/** Sorts by name as a reader expects: ignoring case, and with `É` next to `E`. */
fun List<City>.alphabetical(locale: Locale = Locale.getDefault()): List<City> {
    val collator = Collator.getInstance(locale)
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
