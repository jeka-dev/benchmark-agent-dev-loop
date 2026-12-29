package com.example.weather

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.ConnectException

class HttpCityServiceTest {

    private val requested = mutableListOf<String>()

    /** Runs the real OkHttp client, answering in place of the network. */
    private fun fetch(answer: (Interceptor.Chain) -> Response): List<City> {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requested += "${chain.request().method} ${chain.request().url}"
            answer(chain)
        }.build()
        return runBlocking { HttpCityService(client).cities() }
    }

    private fun fetch(body: String, code: Int = 200) = fetch { chain ->
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(code).message("").body(body.toResponseBody()).build()
    }

    @Test
    fun `requests the cities and reads them`() {
        val cities = fetch(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]"""
        )

        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), cities)
        assertEquals(listOf("GET http://10.0.2.2:8099/cities"), requested)
    }

    @Test
    fun `reads an empty list`() {
        assertEquals(emptyList<City>(), fetch("[]"))
    }

    @Test
    fun `an error status is a failure, even with a readable body`() {
        assertThrows(IOException::class.java) { fetch("[]", code = 500) }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        assertThrows(IOException::class.java) { fetch("<html>") }
        assertThrows(IOException::class.java) { fetch("""[{"name": "Paris"}]""") }
        assertThrows(IOException::class.java) { fetch("") }
    }

    @Test
    fun `an unreachable server is a failure`() {
        assertThrows(IOException::class.java) { fetch { _ -> throw ConnectException() } }
    }

    @Test
    fun `reads the cities whose station is down, with the others`() {
        val cities = fetch(
            """[{"name": "Oslo", "temperature": null, "sky": "snow"}, {"name": "Paris", "temperature": 12.4, "sky": "rain"}]"""
        )

        assertEquals(listOf(City("Oslo", null), City("Paris", 12.4)), cities)
    }
}
