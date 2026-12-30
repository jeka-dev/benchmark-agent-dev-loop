package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.coroutines.executeAsync
import java.io.IOException

fun interface CitySource {

    /** @throws IOException if the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpCitySource(private val client: OkHttpClient, private val url: HttpUrl) : CitySource {

    private val json = Json {
        ignoreUnknownKeys = true
        // A null sky, as for a station that is down, must not reject all the cities.
        coerceInputValues = true
    }

    override suspend fun cities(): List<City> = withContext(Dispatchers.IO) {
        client.newCall(Request(url)).executeAsync().use { response ->
            if (!response.isSuccessful) throw IOException("Unexpected HTTP status ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unexpected answer", e)
            }
        }
    }
}
