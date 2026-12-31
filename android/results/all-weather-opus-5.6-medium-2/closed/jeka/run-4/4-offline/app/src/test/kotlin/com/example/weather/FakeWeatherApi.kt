package com.example.weather

import kotlinx.coroutines.CompletableDeferred
import java.io.IOException

/** Each request waits for the test to answer it. */
class FakeWeatherApi : WeatherApi {

    val requests = mutableListOf<CompletableDeferred<List<City>>>()

    override suspend fun cities(): List<City> =
        CompletableDeferred<List<City>>().also { requests += it }.await()

    fun succeed(vararg cities: City) {
        requests.last().complete(cities.toList())
    }

    fun fail() {
        requests.last().completeExceptionally(IOException("test"))
    }
}
