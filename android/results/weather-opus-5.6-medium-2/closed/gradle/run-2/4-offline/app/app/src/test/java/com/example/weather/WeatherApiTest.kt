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

class WeatherApiTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun fetch() = runBlocking { WeatherApi(server.url("/cities")).cities() }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun `requests the address of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApi.CITIES_URL)
    }

    @Test
    fun `reads the cities`() {
        answer(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                {"name": "Málaga", "temperature": 21, "sky": "sun"}]""",
        )
        assertEquals(listOf(City("Paris", 12.4), City("Málaga", 21.0)), fetch())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `reads an empty list`() {
        answer("[]")
        assertEquals(emptyList<City>(), fetch())
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `an answer that is not a list of cities is a failure`() {
        for (body in listOf("", "<html>", "{}", """[{"name": "Paris"}]""")) {
            answer(body)
            assertThrows("for: $body", IOException::class.java) { fetch() }
        }
    }

    @Test
    fun `an unreachable server is a failure`() {
        val url = server.url("/cities")
        server.close()
        assertThrows(IOException::class.java) { runBlocking { WeatherApi(url).cities() } }
    }

    @Test
    fun `reads a city without temperature among the others`() {
        answer(
            """[{"name": "Paris", "temperature": null, "sky": "rain"},
                {"name": "Rome", "temperature": 18.5, "sky": "sun"}]""",
        )
        assertEquals(listOf(City("Paris", null), City("Rome", 18.5)), fetch())
    }
}
