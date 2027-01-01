package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

fun interface CitiesSource {
    /** @throws IOException when the cities can't be obtained, whatever the reason */
    suspend fun cities(): List<City>
}

class CitiesApi(private val client: OkHttpClient, private val url: HttpUrl) : CitiesSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = runInterruptible(Dispatchers.IO) {
        client.newCall(Request(url)).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unexpected answer", e)
            }
        }
    }
}
