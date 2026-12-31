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

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `requests and reads the cities`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), source.cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        answer("<html>Sign in</html>")
        assertFails()
        answer("""[{"name": "Paris"}]""")
        assertFails()
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.close()
        assertFails()
    }

    @Test
    fun `the address is the one of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }

    @Test
    fun `a city whose station is down has no temperature`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", null), City("Oslo", -3.0)), source.cities())
    }
}
