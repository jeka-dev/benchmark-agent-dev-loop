package com.example.weather

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

fun interface CitiesSource {

    /** @throws IOException when the cities can't be obtained, whatever the reason. */
    suspend fun fetch(): List<City>
}

class CitiesClient(private val http: OkHttpClient, private val url: String) : CitiesSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetch(): List<City> = withContext(Dispatchers.IO) {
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
