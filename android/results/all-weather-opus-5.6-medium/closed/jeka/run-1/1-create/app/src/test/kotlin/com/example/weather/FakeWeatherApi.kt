package com.example.weather

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** Keeps the requests pending until the test answers them. */
class FakeWeatherApi : WeatherApi {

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
