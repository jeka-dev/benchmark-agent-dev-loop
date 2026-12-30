package com.example.weather

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

fun interface WeatherApi {

    /** @throws IOException when the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpWeatherApi(
    baseUrl: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build(),
) : WeatherApi {

    private val request = Request.Builder().url("$baseUrl/cities").build()

    override suspend fun cities(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                val cities = try {
                    response.use(::parse)
                } catch (e: IOException) {
                    return continuation.resumeWithException(e)
                }
                continuation.resume(cities)
            }
        })
    }

    private fun parse(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        try {
            return json.decodeFromString(response.body.string())
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer", e)
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
