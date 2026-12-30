package com.example.weather

import kotlinx.serialization.Serializable

/** A city, as the server sends it. The fields that the screen does not show are ignored. */
@Serializable
data class City(val name: String, val temperature: Double)
