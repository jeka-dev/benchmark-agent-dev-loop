package com.example.weather

import kotlinx.coroutines.CompletableDeferred
import java.io.IOException

/** Each request waits until the test answers it. */
class FakeCitiesSource : CitiesSource {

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
