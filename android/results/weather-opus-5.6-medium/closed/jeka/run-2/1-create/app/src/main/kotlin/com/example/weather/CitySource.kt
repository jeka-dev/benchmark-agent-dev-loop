package com.example.weather

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun interface CitySource {

    /** @throws IOException when the cities cannot be obtained, whatever the reason. */
    suspend fun fetch(): List<City>
}

class HttpCitySource(
    private val url: String,
    private val client: OkHttpClient = OkHttpClient(),
) : CitySource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetch(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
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
        if (!response.isSuccessful) throw IOException("HTTP ${response.code} from $url")
        val body = response.body!!.string()
        return try {
            json.decodeFromString<List<City>>(body)
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer from $url", e)
        }
    }
}
