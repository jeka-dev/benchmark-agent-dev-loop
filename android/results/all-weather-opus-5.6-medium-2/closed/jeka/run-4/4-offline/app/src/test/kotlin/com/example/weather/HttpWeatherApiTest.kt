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

class HttpWeatherApiTest {

    private val server = MockWebServer()
    private lateinit var api: WeatherApi

    @Before
    fun start() {
        server.start()
        api = HttpWeatherApi(OkHttpClient(), server.url("/cities").toString())
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { api.cities() } }
    }

    @Test
    fun `reads the cities`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), api.cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `ignores the fields it doesn't know`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 20}]""")
        assertEquals(listOf(City("Paris", 12.4, "rain")), api.cities())
    }

    @Test
    fun `a city whose station is down has no temperature, and the others keep theirs`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", null, "rain"), City("Oslo", -3.0, "snow")), api.cities())
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `an answer that isn't the expected JSON is a failure`() {
        answer("<html></html>")
        assertFails()
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.close()
        assertFails()
    }

    @Test
    fun `the application requests the machine that runs the emulator`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }
}
