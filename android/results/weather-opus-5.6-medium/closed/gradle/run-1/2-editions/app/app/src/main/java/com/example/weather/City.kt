package com.example.weather

import java.text.Collator
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** A city as the server describes it. The other fields of the answer are ignored. */
@Serializable
data class City(val name: String, val temperature: Double)

/** The temperature rounded to the nearest integer, as `12 °C`. */
fun City.temperatureText(): String = "${temperature.roundToInt()} °C"

/** In the alphabetical order of the user's language: case and accents do not set names apart. */
fun List<City>.sortedAlphabetically(collator: Collator = Collator.getInstance()): List<City> =
    sortedWith { a, b -> collator.compare(a.name, b.name) }
