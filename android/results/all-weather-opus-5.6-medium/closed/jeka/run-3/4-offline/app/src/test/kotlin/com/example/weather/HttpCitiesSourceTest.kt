package com.example.weather

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

class HttpCitiesSourceTest {

    private val server = MockWebServer()
    private lateinit var source: HttpCitiesSource

    @Before
    fun start() {
        server.start()
        source = HttpCitiesSource(server.url("/cities").toString())
    }

    @After
    fun stop() = server.shutdown()

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.fetch() } }
    }

    @Test
    fun `reads the cities`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]"""
            )
        )
        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), source.fetch())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.path)
    }

    @Test
    fun `reads a city whose station is down, with the others`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]"""
            )
        )
        assertEquals(listOf(City("Paris", null), City("Oslo", -3.0)), source.fetch())
    }

    @Test
    fun `fails on an HTTP error`() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("[]"))
        assertFails()
    }

    @Test
    fun `fails on an answer that is not the expected JSON`() {
        for (body in listOf("", "<html>", "{}", """[{"name": "Paris"}]""")) {
            server.enqueue(MockResponse().setBody(body))
            assertFails()
        }
    }

    @Test
    fun `fails when the server is down`() {
        server.shutdown()
        assertFails()
    }
}
