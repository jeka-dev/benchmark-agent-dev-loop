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

fun interface WeatherSource {

    /** @throws IOException if the cities can't be obtained, whatever the reason. */
    suspend fun cities(): List<City>
}

class HttpWeatherSource(
    private val url: String = CITIES_URL,
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build(),
) : WeatherSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cities(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                val cities = try {
                    response.use(::parse)
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                    return
                }
                continuation.resume(cities)
            }
        })
    }

    private fun parse(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("HTTP ${response.code} from $url")
        return try {
            json.decodeFromString<List<City>>(response.body.string())
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer from $url", e)
        }
    }

    companion object {
        /** `10.0.2.2` is the machine running the emulator. Also declared in `network_security_config.xml`. */
        const val CITIES_URL = "http://10.0.2.2:8099/cities"
    }
}
