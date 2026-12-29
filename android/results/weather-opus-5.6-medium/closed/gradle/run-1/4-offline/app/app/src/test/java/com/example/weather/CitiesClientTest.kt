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

class CitiesClientTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun request() = runBlocking { CitiesClient(server.url("/cities").toString()).cities() }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun `requests the address of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", CitiesClient.CITIES_URL)
    }

    @Test
    fun `reads the cities`() {
        answer(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                {"name": "Zürich", "temperature": -3, "sky": "snow"}]""",
        )
        assertEquals(listOf(City("Paris", 12.4), City("Zürich", -3.0)), request())
        val sent = server.takeRequest()
        assertEquals("GET", sent.method)
        assertEquals("/cities", sent.url.encodedPath)
    }

    @Test
    fun `reads a city without temperature among the others`() {
        answer(
            """[{"name": "Paris", "temperature": null, "sky": "rain"},
                {"name": "Oslo", "temperature": 1.2, "sky": "sun"}]""",
        )
        assertEquals(listOf(City("Paris", null), City("Oslo", 1.2)), request())
    }

    @Test
    fun `reads an empty list`() {
        answer("[]")
        assertEquals(emptyList<City>(), request())
    }

    @Test
    fun `an HTTP error is a failure, even with a readable body`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        answer("<html>")
        assertThrows(IOException::class.java) { request() }
        answer("""[{"name": "Paris"}]""")
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an unreachable server is a failure`() {
        val url = server.url("/cities").toString()
        server.close()
        assertThrows(IOException::class.java) { runBlocking { CitiesClient(url).cities() } }
    }
}
