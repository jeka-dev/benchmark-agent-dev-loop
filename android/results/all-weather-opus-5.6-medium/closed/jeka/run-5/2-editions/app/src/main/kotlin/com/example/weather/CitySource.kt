package com.example.weather

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

fun interface CitySource {

    /** @throws IOException if the cities cannot be obtained, whatever the reason */
    suspend fun fetch(): List<City>
}

class HttpCitySource(
    private val url: String,
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build(),
) : CitySource {

    override suspend fun fetch(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            // Runs in a thread of OkHttp: the answer is read and parsed out of the main thread
            override fun onResponse(call: Call, response: Response) =
                continuation.resumeWith(runCatching { response.use(::readCities) })
        })
    }

    private fun readCities(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("HTTP status ${response.code}")
        return try {
            parseCities(response.body.string())
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer", e)
        }
    }
}
