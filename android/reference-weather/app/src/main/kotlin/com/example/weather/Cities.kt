package com.example.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@Serializable
data class City(val name: String, val temperature: Double? = null)

private val json = Json { ignoreUnknownKeys = true }

fun parse(text: String): List<City> = json.decodeFromString<List<City>>(text).sortedBy { it.name }

fun City.label() = temperature?.let { "${it.roundToInt()} °C" } ?: "–"
