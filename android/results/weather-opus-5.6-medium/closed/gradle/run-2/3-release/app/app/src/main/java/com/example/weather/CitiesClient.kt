package com.example.weather

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

fun interface CitiesSource {
    /** Requests the cities; throws an [IOException] when they can't be obtained. */
    suspend fun cities(): List<City>
}

class CitiesClient(
    private val url: HttpUrl = "http://10.0.2.2:8099/cities".toHttpUrl(),
    private val client: OkHttpClient = OkHttpClient(),
) : CitiesSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) {
                continuation.resumeWith(runCatching { response.use(::parse) })
            }

            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWith(Result.failure(e))
            }
        })
    }

    private fun parse(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("Unexpected HTTP status ${response.code}")
        return try {
            json.decodeFromString<List<City>>(response.body.string())
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer", e)
        }
    }
}
