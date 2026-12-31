package com.example.weather

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** Each request waits until the test answers it. */
class FakeCitySource : CitySource {

    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun cities(): List<City> =
        CompletableDeferred<List<City>>().also { requests += it }.await()

    fun succeed(vararg cities: City) {
        requests.last().complete(cities.toList())
    }

    fun fail() {
        requests.last().completeExceptionally(IOException("unreachable"))
    }
}
