package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** What the app uses of a city sent by the server: the other fields are ignored. */
@Serializable
data class City(
    val name: String,
    /** `null` when the station of the city is down. */
    val temperature: Double?,
) {

    /** The temperature as shown on screen: `12 °C`, or `–` when it is unknown. */
    val temperatureText: String
        get() = if (temperature == null) "–" else "${temperature.roundToInt()} °C"
}

/** Alphabetical order as people expect it: ignoring case, and with `Évreux` next to `Evreux`. */
fun List<City>.sortedByName(collator: Collator = Collator.getInstance()): List<City> =
    sortedWith { a, b -> collator.compare(a.name, b.name) }
