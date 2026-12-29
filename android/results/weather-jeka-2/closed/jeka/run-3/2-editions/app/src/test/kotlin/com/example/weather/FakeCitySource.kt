package com.example.weather

import kotlinx.coroutines.CompletableDeferred

/** Each request waits until the test completes it. */
class FakeCitySource : CitySource {

    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun fetch(): List<City> =
        CompletableDeferred<List<City>>().also { requests += it }.await()
}
