package com.example.weather

import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class HttpCitySourceTest {

    private val server = MockWebServer()
    private lateinit var source: CitySource

    @Before
    fun start() {
        server.start()
        source = HttpCitySource(OkHttpClient(), server.url("/cities").toString())
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `the emulator host is requested`() {
        assertEquals("http://10.0.2.2:8099/cities", CITIES_URL)
    }

    @Test
    fun `cities are read from the JSON array`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), source.cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `a null temperature does not prevent from reading the cities`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", null, "rain"), City("Oslo", -3.0, "snow")), source.cities())
    }

    @Test
    fun `unknown fields are ignored`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 5}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain")), source.cities())
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        answer("<html>")
        assertFails()
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.close()
        assertFails()
    }
}
