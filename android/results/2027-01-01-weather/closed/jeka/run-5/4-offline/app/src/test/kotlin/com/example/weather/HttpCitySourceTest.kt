package com.example.weather

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

class HttpCitySourceTest {

    private val server = MockWebServer()
    private lateinit var source: HttpCitySource

    @Before
    fun start() {
        server.start()
        source = HttpCitySource(server.url("/cities").toString())
    }

    @After
    fun stop() = server.close()

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.fetch() } }
    }

    @Test
    fun `address is the one of the contract`() = assertEquals("http://10.0.2.2:8099/cities", CITIES_URL)

    @Test
    fun `cities are requested with GET`() = runBlocking {
        server.enqueue(MockResponse(body = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}]"""))

        assertEquals(listOf(City("Paris", 12.4)), source.fetch())

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `error status is a failure`() {
        server.enqueue(MockResponse(code = 500, body = "[]"))
        assertFails()
    }

    @Test
    fun `unreadable answer is a failure`() {
        server.enqueue(MockResponse(body = "<html>"))
        assertFails()
    }

    @Test
    fun `unreachable server is a failure`() {
        server.close()
        assertFails()
    }
}
