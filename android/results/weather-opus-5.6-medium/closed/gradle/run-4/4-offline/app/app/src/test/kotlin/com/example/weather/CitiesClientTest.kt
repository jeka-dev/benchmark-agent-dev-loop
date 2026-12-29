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

class CitiesClientTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun cities() = runBlocking { CitiesClient(server.url("/cities")).cities() }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun `reads the cities of the answer`() {
        answer(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                {"name": "Kraków", "temperature": -3, "sky": "snow"}]""",
        )

        assertEquals(listOf(City("Paris", 12.4), City("Kraków", -3.0)), cities())

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun `reads a city whose temperature is null among the others`() {
        answer(
            """[{"name": "Paris", "temperature": null, "sky": "rain"},
                {"name": "Oslo", "temperature": -3.6, "sky": "snow"}]""",
        )
        assertEquals(listOf(City("Paris", null), City("Oslo", -3.6)), cities())
    }

    @Test
    fun `reads an empty answer`() {
        answer("[]")
        assertEquals(emptyList<City>(), cities())
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        answer("<html>")
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `a city without temperature is a failure`() {
        answer("""[{"name": "Paris"}]""")
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.close()
        assertThrows(IOException::class.java) { cities() }
    }
}
