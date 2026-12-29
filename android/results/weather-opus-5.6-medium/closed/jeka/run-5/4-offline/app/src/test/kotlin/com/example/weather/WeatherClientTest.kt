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

class WeatherClientTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun request() = runBlocking { WeatherClient(server.url("/cities").toString()).cities() }

    @Test
    fun `requests the address of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherClient.CITIES_URL)
    }

    @Test
    fun `reads the cities`() {
        server.enqueue(MockResponse(body = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
            {"name": "Oslo", "temperature": -3, "sky": "snow", "wind": 5}]"""))
        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), request())
        val sent = server.takeRequest()
        assertEquals("GET", sent.method)
        assertEquals("/cities", sent.url.encodedPath)
    }

    @Test
    fun `a city without temperature does not prevent from reading the others`() {
        server.enqueue(MockResponse(body = """[{"name": "Paris", "temperature": null, "sky": "rain"},
            {"name": "Rome", "sky": "sun"}, {"name": "Oslo", "temperature": -3.0, "sky": "snow"}]"""))
        assertEquals(listOf(City("Paris", null), City("Rome", null), City("Oslo", -3.0)), request())
    }

    @Test
    fun `an HTTP error is a failure`() {
        server.enqueue(MockResponse(code = 500, body = "[]"))
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        server.enqueue(MockResponse(body = "<html>"))
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an unreachable server is a failure`() {
        val url = server.url("/cities").toString()
        server.close()
        assertThrows(IOException::class.java) { runBlocking { WeatherClient(url).cities() } }
    }
}
