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

fun interface CitiesSource {
    /** @throws IOException when the cities cannot be obtained, for whatever reason. */
    suspend fun cities(): List<City>
}

class HttpCitiesSource(
    private val url: String = "http://10.0.2.2:8099/cities",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build(),
) : CitiesSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) =
                continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                val cities = try {
                    response.use(::read)
                } catch (e: IOException) {
                    return continuation.resumeWithException(e)
                }
                continuation.resume(cities)
            }
        })
    }

    private fun read(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("HTTP status ${response.code}")
        return try {
            json.decodeFromString(response.body.string())
        } catch (e: SerializationException) {
            throw IOException("Invalid answer", e)
        }
    }
}
