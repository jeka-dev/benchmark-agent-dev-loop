package com.example.weather

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

fun interface CitySource {
    /** @throws IOException when the cities cannot be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpCitySource(private val client: OkHttpClient, url: HttpUrl) : CitySource {

    private val request = Request.Builder().url(url).build()
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val cities = try {
                    response.use(::read)
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                    return
                }
                continuation.resume(cities)
            }
        })
    }

    private fun read(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("Unexpected status: ${response.code}")
        val body = response.body.string()
        return try {
            json.decodeFromString<List<City>>(body)
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer", e)
        }
    }
}
