package com.example.weather

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

fun interface CitiesSource {

    /** Requests the cities. Throws an [IOException] when they can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class CitiesClient(
    private val url: String = "http://10.0.2.2:8099/cities",
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build(),
) : CitiesSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = runInterruptible(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Unexpected status ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unexpected answer", e)
            }
        }
    }
}
