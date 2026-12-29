package com.example.weather

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

class CitiesClientTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun request() = runBlocking { CitiesClient(server.url("/cities")).cities() }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun `the address is the one of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", CitiesClient.CITIES_URL)
    }

    @Test
    fun `cities are read from the answer`() {
        answer(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                {"name": "Oslo", "temperature": -3, "sky": "snow"}]""",
        )

        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), request())

        val sent = server.takeRequest()
        assertEquals("GET", sent.method)
        assertEquals("/cities", sent.url.encodedPath)
    }

    @Test
    fun `a city whose temperature is null is read with the others`() {
        answer(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                {"name": "Oslo", "temperature": null, "sky": "snow"}]""",
        )
        assertEquals(listOf(City("Paris", 12.4), City("Oslo", null)), request())
    }

    @Test
    fun `an empty array is a success`() {
        answer("[]")
        assertEquals(emptyList<City>(), request())
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        for (body in listOf("", "<html></html>", """{"name": "Paris"}""", """[{"name": "Paris"}]""")) {
            answer(body)
            assertThrows(body, IOException::class.java) { request() }
        }
    }

    @Test
    fun `an unreachable server is a failure`() {
        val url = server.url("/cities")
        server.close()
        assertThrows(IOException::class.java) { runBlocking { CitiesClient(url).cities() } }
    }
}
