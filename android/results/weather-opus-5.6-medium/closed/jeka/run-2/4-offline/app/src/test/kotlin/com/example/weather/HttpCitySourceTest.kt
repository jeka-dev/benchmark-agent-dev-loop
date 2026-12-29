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

class HttpCitySourceTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.shutdown()

    @Test
    fun `reads the cities, ignoring the fields it does not know`() {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Évry", "temperature": -3}]"""
            )
        )

        assertEquals(listOf(City("Paris", 12.4), City("Évry", -3.0)), fetch())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.path)
    }

    @Test
    fun `a null temperature is unknown, and the other cities are read`() {
        server.enqueue(
            MockResponse().setBody("""[{"name": "Oslo", "temperature": null}, {"name": "Paris", "temperature": 12.4}]""")
        )
        assertEquals(listOf(City("Oslo", null), City("Paris", 12.4)), fetch())
    }

    @Test
    fun `an HTTP error is a failure`() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("[]"))
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        listOf("<html>", "", "{}", """[{"name": "Paris"}]""").forEach { body ->
            server.enqueue(MockResponse().setBody(body))
            assertThrows(body, IOException::class.java) { fetch() }
        }
    }

    @Test
    fun `a server that does not answer is a failure`() {
        val source = HttpCitySource(server.url("/cities").toString())
        server.shutdown()
        assertThrows(IOException::class.java) { runBlocking { source.fetch() } }
    }

    @Test
    fun `the application requests the URL of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }

    private fun fetch() = runBlocking { HttpCitySource(server.url("/cities").toString()).fetch() }
}
