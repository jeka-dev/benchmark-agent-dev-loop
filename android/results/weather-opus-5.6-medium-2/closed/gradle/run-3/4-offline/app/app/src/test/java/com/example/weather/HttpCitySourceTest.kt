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
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `the address is the one of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", HttpCitySource.CITIES_URL)
    }

    @Test
    fun `cities are read from the answer`() = runBlocking {
        server.enqueue(
            MockResponse(
                body = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Évry", "temperature": -3, "sky": "snow"}]""",
            )
        )

        assertEquals(listOf(City("Paris", 12.4), City("Évry", -3.0)), source.cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `a null temperature is read, along with the other cities`() = runBlocking {
        server.enqueue(
            MockResponse(
                body = """[{"name": "Paris", "temperature": null, "sky": "rain"},
                    {"name": "Lyon", "temperature": 15, "sky": "sun"}]""",
            )
        )

        assertEquals(listOf(City("Paris", null), City("Lyon", 15.0)), source.cities())
    }

    @Test
    fun `an HTTP error is a failure`() {
        server.enqueue(MockResponse(code = 500, body = "[]"))
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        server.enqueue(MockResponse(body = "<html></html>"))
        assertFails()
        server.enqueue(MockResponse(body = """[{"name": "Paris"}]"""))
        assertFails()
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.close()
        assertFails()
    }
}
