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

class CityApiTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun cities() = runBlocking { CityApi(server.url("/cities").toString()).cities() }

    @Test
    fun `reads the cities`() {
        server.enqueue(
            MockResponse(
                body = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Évreux", "temperature": -3, "sky": "snow"}]""",
            ),
        )

        assertEquals(listOf(City("Paris", 12.4), City("Évreux", -3.0)), cities())

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `reads a city whose temperature is null, and the others`() {
        server.enqueue(
            MockResponse(
                body = """[{"name": "Paris", "temperature": null, "sky": null},
                    {"name": "Oslo", "temperature": 1.5, "sky": "sun"}]""",
            ),
        )
        assertEquals(listOf(City("Paris", null), City("Oslo", 1.5)), cities())
    }

    @Test
    fun `reads an empty list`() {
        server.enqueue(MockResponse(body = "[]"))
        assertEquals(emptyList<City>(), cities())
    }

    @Test
    fun `an HTTP error is a failure, even with a readable body`() {
        server.enqueue(MockResponse(code = 500, body = "[]"))
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        for (body in listOf(
            "",
            "<html></html>",
            "{}",
            "null",
            "[null]",
            """[{"name": "Paris"}]""",
            """[{"name": null, "temperature": 1}]""",
            """[{"name": "Paris", "temperature": "NaN"}]""",
            """[{"name": "Paris", "temperature": 1e999}]""",
            """[{"name": "Paris", "temp""",
        )) {
            server.enqueue(MockResponse(body = body))
            assertThrows(body, IOException::class.java) { cities() }
        }
    }

    @Test
    fun `an unreachable server is a failure`() {
        val url = server.url("/cities").toString()
        server.close()
        assertThrows(IOException::class.java) { runBlocking { CityApi(url).cities() } }
    }
}
