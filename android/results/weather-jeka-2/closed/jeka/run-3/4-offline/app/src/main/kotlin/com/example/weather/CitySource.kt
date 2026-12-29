package com.example.weather

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** From an Android emulator, 10.0.2.2 is the machine that runs it. */
const val CITIES_URL = "http://10.0.2.2:8099/cities"

fun interface CitySource {

    /** @throws IOException if the cities can't be obtained, whatever the reason */
    suspend fun fetch(): List<City>
}

class HttpCitySource(
    private val client: OkHttpClient = OkHttpClient(),
    private val url: String = CITIES_URL,
) : CitySource {

    override suspend fun fetch(): List<City> = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(Request.Builder().url(url).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                val cities = try {
                    response.use(::readCities)
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                    return
                }
                continuation.resume(cities)
            }
        })
    }

    private fun readCities(response: Response): List<City> {
        if (!response.isSuccessful) throw IOException("HTTP ${response.code} from $url")
        val text = response.body.string()
        return try {
            parseCities(text)
        } catch (e: IllegalArgumentException) { // SerializationException is one
            throw IOException("Unexpected answer from $url", e)
        }
    }
}
