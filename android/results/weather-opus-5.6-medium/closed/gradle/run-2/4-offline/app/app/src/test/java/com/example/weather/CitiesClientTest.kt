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

class CitiesClientTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun request() = runBlocking { CitiesClient(server.url("/cities")).cities() }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    @Test
    fun `cities are read from the JSON answer`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "São Paulo", "temperature": 25, "sky": "sun"}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain"), City("São Paulo", 25.0, "sun")), request())

        val received = server.takeRequest()
        assertEquals("GET", received.method)
        assertEquals("/cities", received.url.encodedPath)
    }

    @Test
    fun `null temperature is accepted`() {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": 3.0, "sky": "sun"}]""")
        assertEquals(listOf(City("Paris", null, "rain"), City("Oslo", 3.0, "sun")), request())
    }

    @Test
    fun `unknown fields are ignored`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 3}]""")
        assertEquals(listOf(City("Paris", 12.4, "rain")), request())
    }

    @Test
    fun `HTTP error is a failure`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `malformed answer is a failure`() {
        answer("<html></html>")
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `unreachable server is a failure`() {
        val url = server.url("/cities")
        server.close()
        assertThrows(IOException::class.java) { runBlocking { CitiesClient(url).cities() } }
    }
}
