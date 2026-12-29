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

fun interface CitySource {
    /** @throws IOException when the cities cannot be obtained, whatever the reason. */
    suspend fun fetch(): List<City>
}

class CityClient(
    private val url: String,
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build(),
) : CitySource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetch(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = http.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                try {
                    continuation.resume(response.use(::parse))
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                }
            }
        })
    }

    private fun parse(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        return try {
            json.decodeFromString<List<City>>(response.body!!.string())
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer", e)
        }
    }
}
