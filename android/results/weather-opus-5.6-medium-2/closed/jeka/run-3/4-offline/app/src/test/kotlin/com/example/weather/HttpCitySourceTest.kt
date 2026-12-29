package com.example.weather

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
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
        source = HttpCitySource(OkHttpClient(), server.url("/cities"))
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `requests the url of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }

    @Test
    fun `reads the cities`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), source.cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `ignores the unknown fields`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 5}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain")), source.cities())
    }

    @Test
    fun `reads a city whose station is down, with the others`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Rome", "temperature": null, "sky": null}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", null, "rain"), City("Rome", null), City("Oslo", -3.0, "snow")), source.cities())
    }

    @Test
    fun `fails on an HTTP error`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `fails on an answer that is not the expected JSON`() {
        answer("<html></html>")
        assertFails()
    }

    @Test
    fun `fails when the server is unreachable`() {
        server.close()
        assertFails()
    }
}
