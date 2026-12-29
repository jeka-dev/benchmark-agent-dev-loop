package com.example.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Collator

/** @property temperature null when the station of the city is down. */
@Serializable
data class City(val name: String, val temperature: Double?) {

    /** The temperature rounded to the nearest integer, as `12 °C`, or `–` when it is unknown. */
    val temperatureText: String
        get() = if (temperature == null) "–" else "${Math.round(temperature)} °C"
}

/** Reads and writes the cities, for the server and for the device. */
val cityJson = Json { ignoreUnknownKeys = true }

/** Sorts as a reader expects: neither case nor accents send a city to the end of the list. */
fun List<City>.inAlphabeticalOrder(): List<City> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(a.name, b.name) }
}
