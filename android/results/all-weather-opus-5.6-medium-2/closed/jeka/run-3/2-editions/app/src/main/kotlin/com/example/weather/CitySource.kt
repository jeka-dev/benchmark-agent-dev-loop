package com.example.weather

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun interface CitySource {

    /** @throws IOException when the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpCitySource(private val client: OkHttpClient, private val url: HttpUrl) : CitySource {

    override suspend fun cities(): List<City> {
        val body = client.newCall(Request.Builder().url(url).build()).awaitBody()
        return try {
            json.decodeFromString<List<City>>(body)
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer from $url", e)
        }
    }

    private suspend fun Call.awaitBody(): String = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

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

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
