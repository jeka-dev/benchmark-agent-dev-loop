package com.example.weather

import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CityClientTest {

    private val server = MockWebServer()
    private val client = CityClient(server.url("/cities").toString())

    @After
    fun stop() = server.shutdown()

    private fun fetch() = runBlocking { client.fetch() }

    @Test
    fun `reads the cities`() {
        server.enqueue(MockResponse().setBody("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}]"""))
        assertEquals(listOf(City("Paris", 12.4, "rain")), fetch())
        assertEquals("/cities", server.takeRequest().path)
    }

    @Test
    fun `accepts integer temperatures and unknown fields`() {
        server.enqueue(MockResponse().setBody("""[{"name": "Oslo", "temperature": -3, "sky": "snow", "wind": 5}]"""))
        assertEquals(listOf(City("Oslo", -3.0, "snow")), fetch())
    }

    @Test
    fun `accepts a city whose station is down, among others`() {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Oslo", "temperature": null, "sky": null}, {"name": "Paris", "temperature": 12.4, "sky": "rain"}]"""
            )
        )
        assertEquals(listOf(City("Oslo", null), City("Paris", 12.4, "rain")), fetch())
    }

    @Test
    fun `an HTTP error is a failure`() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("[]"))
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        server.enqueue(MockResponse().setBody("<html>"))
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.shutdown()
        assertThrows(IOException::class.java) { fetch() }
    }
}
