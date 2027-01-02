package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** A city, as sent by the server. The fields the app does not show are ignored. */
@Serializable
data class City(val name: String, val temperature: Double) {

    val temperatureLabel: String
        get() = "${temperature.roundToInt()} °C"
}

/** Alphabetical order for a reader: neither case nor accents send a city to the end of the list. */
fun List<City>.sortedByName(): List<City> = sortedWith(compareBy(Collator.getInstance()) { it.name })
