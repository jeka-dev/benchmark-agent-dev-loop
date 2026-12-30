package com.example.weather

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** Each request waits for the test to answer it. */
class FakeCitiesSource : CitiesSource {

    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun cities(): List<City> =
        CompletableDeferred<List<City>>().also { requests += it }.await()

    fun succeed(vararg cities: City) {
        requests.last().complete(cities.toList())
    }

    fun fail() {
        requests.last().completeExceptionally(IOException("down"))
    }
}
