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

fun interface CitySource {
    /** @throws IOException when the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpCitySource(
    private val url: String = CITIES_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build(),
) : CitySource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).executeAsync().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unexpected answer", e)
            }
        }
    }

    companion object {
        /** From an Android emulator, 10.0.2.2 is the machine that runs it. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
