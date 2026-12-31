package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

fun interface WeatherApi {

    /** @throws IOException when the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpWeatherApi(private val client: OkHttpClient, url: String) : WeatherApi {

    private val request = Request.Builder().url(url).build()

    private val json = Json { ignoreUnknownKeys = true }

    // Interruptible: cancelling the coroutine aborts the request
    override suspend fun cities(): List<City> = runInterruptible(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP status ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unexpected answer", e)
            }
        }
    }
}
