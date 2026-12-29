package com.example.weather

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

fun interface CitySource {

    /** @throws IOException when the cities cannot be obtained, whatever the reason. */
    suspend fun fetch(): List<City>
}

class HttpCitySource(private val url: String, private val client: OkHttpClient = OkHttpClient()) : CitySource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetch(): List<City> = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} from $url")
            try {
                json.decodeFromString<List<City>>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Unreadable answer from $url", e)
            }
        }
    }
}
