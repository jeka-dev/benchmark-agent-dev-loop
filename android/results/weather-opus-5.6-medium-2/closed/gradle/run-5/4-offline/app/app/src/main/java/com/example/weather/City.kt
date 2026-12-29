package com.example.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A city, as the server sends it. The fields that the screen does not show are ignored.
 *
 * @property temperature null when the station of the city is down.
 */
@Serializable
data class City(val name: String, val temperature: Double?)

/** Reads the cities from the server, and those that the device keeps. */
internal val CitiesJson = Json { ignoreUnknownKeys = true }
