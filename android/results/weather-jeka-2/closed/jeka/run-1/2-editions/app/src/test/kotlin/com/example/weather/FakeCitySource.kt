package com.example.weather

import kotlinx.coroutines.CompletableDeferred

/** Requests stay pending until the test answers them. */
class FakeCitySource : CitySource {
    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun cities(): List<City> = CompletableDeferred<List<City>>().also { requests += it }.await()
}

val PARIS = City("Paris", 12.4, "rain")
val OSLO = City("Oslo", -3.6, "snow")
