package com.example.weather

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync

fun interface WeatherApi {

    /** @throws IOException if the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpWeatherApi(
    private val url: String = "http://10.0.2.2:8099/cities",
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build(),
) : WeatherApi {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).executeAsync().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unexpected answer", e)
            }
        }
    }
}
