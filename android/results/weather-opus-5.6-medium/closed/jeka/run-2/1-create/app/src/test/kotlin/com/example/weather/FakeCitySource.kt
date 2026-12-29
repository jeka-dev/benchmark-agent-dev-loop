package com.example.weather

import kotlinx.coroutines.CompletableDeferred
import java.io.IOException

/** Leaves each request pending until the test answers it. */
class FakeCitySource : CitySource {

    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun fetch(): List<City> =
        CompletableDeferred<List<City>>().also { requests += it }.await()

    fun succeed(vararg cities: City) {
        requests.last().complete(cities.toList())
    }

    fun fail() {
        requests.last().completeExceptionally(IOException("unreachable"))
    }
}
