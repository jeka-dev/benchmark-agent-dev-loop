package com.example.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

const val CITIES_URL = "http://10.0.2.2:8099/cities"

fun interface CitySource {

    /** Requests the cities. Throws an [IOException] if they can't be obtained, whatever the reason. */
    suspend fun fetch(): List<City>
}

class HttpCitySource(
    private val url: String = CITIES_URL,
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build(),
) : CitySource {

    override suspend fun fetch(): List<City> = runInterruptible(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            try {
                parseCities(response.body.string())
            } catch (e: IllegalArgumentException) {
                throw IOException("Unreadable answer", e)
            }
        }
    }
}
