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
    /** @throws IOException when the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpCitySource(
    private val url: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .build(),
) : CitySource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> {
        val body = get()
        return try {
            json.decodeFromString<List<City>>(body)
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer from $url", e)
        }
    }

    private suspend fun get(): String = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val body = try {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP ${it.code} from $url")
                        it.body!!.string()
                    }
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                    return
                }
                continuation.resume(body)
            }
        })
    }
}
