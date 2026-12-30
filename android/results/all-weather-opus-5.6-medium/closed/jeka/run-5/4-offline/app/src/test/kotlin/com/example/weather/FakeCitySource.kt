package com.example.weather

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** Its requests stay pending until the test answers them. */
class FakeCitySource : CitySource {

    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun fetch(): List<City> = CompletableDeferred<List<City>>().also { requests += it }.await()

    fun succeed(vararg cities: City) {
        requests.last().complete(cities.toList())
    }

    fun fail() {
        requests.last().completeExceptionally(IOException("Network is down"))
    }
}
