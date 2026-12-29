package com.example.weather

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync

fun interface CitiesSource {
    /** @throws IOException when the cities cannot be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpCitiesSource(
    private val url: HttpUrl = CITIES_URL.toHttpUrl(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build(),
) : CitiesSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = withContext(Dispatchers.IO) {
        client.newCall(Request(url)).executeAsync().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unreadable answer", e)
            }
        }
    }

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
