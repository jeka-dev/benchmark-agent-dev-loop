package com.example.weather

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class HttpCitiesSourceTest {

    private val server = MockWebServer()
    private lateinit var source: HttpCitiesSource

    @Before
    fun start() {
        server.start()
        val client = OkHttpClient.Builder().callTimeout(2, TimeUnit.SECONDS).build()
        source = HttpCitiesSource(server.url("/cities"), client)
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `the address is the one of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", HttpCitiesSource.CITIES_URL)
    }

    @Test
    fun `the cities are read from the answer`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), source.cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.target)
    }

    @Test
    fun `a city whose station is down has no temperature, and the others are kept`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": null, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", 12.4), City("Oslo", null)), source.cities())
    }

    @Test
    fun `an empty array is a success`() = runBlocking {
        answer("[]")
        assertEquals(emptyList<City>(), source.cities())
    }

    @Test
    fun `an HTTP error is a failure, even with cities in it`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}]""", code = 500)
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        for (body in listOf("", "<html></html>", "{}", """[{"name": "Paris"}]""")) {
            answer(body)
            assertFails()
        }
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.close()
        assertFails()
    }
}
