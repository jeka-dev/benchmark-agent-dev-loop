package com.example.weather

import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class HttpWeatherApiTest {

    private val server = MockWebServer()
    private lateinit var api: WeatherApi

    @Before
    fun start() {
        server.start()
        api = HttpWeatherApi("http://localhost:${server.port}")
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { api.cities() } }
    }

    @Test
    fun `gets the cities`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3}]""")

        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), api.cities())

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `fails on an HTTP error`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `fails when the answer is not the expected JSON`() {
        answer("<html>")
        assertFails()
        answer("""[{"name": "Paris"}]""")
        assertFails()
    }

    @Test
    fun `fails when the server is unreachable`() {
        server.close()
        assertFails()
    }

    @Test
    fun `a city whose station is down has no temperature`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": -3}]""")

        assertEquals(listOf(City("Paris", null), City("Oslo", -3.0)), api.cities())
    }
}
