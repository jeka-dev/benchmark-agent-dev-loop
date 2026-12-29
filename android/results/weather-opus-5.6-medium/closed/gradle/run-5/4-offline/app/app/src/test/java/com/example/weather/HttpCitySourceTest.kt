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
        source = HttpCitySource(OkHttpClient(), server.url("/cities"))
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `cities are read from the answer`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Málaga", "temperature": 21, "sky": "sun"}]""")

        assertEquals(listOf(City("Paris", 12.4), City("Málaga", 21.0)), source.cities())

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `temperature can be null`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": 1.5, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", null), City("Oslo", 1.5)), source.cities())
    }

    @Test
    fun `no city is a valid answer`() = runBlocking {
        answer("[]")
        assertEquals(emptyList<City>(), source.cities())
    }

    @Test
    fun `error status is a failure`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `answer that is not the expected JSON is a failure`() {
        answer("<html></html>")
        assertFails()
        answer("""[{"name": "Paris"}]""")
        assertFails()
    }

    @Test
    fun `unreachable server is a failure`() {
        server.close()
        assertFails()
    }
}
