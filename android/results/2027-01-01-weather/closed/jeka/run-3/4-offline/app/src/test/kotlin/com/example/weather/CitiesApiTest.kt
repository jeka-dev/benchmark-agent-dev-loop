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

class CitiesApiTest {

    private val server = MockWebServer()
    private lateinit var api: CitiesApi

    @Before
    fun start() {
        server.start()
        api = CitiesApi(OkHttpClient(), server.url("/cities"))
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { api.cities() } }
    }

    @Test
    fun `reads the cities`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Évreux", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4), City("Évreux", -3.0)), api.cities())
        assertEquals("GET /cities HTTP/1.1", server.takeRequest().requestLine)
    }

    @Test
    fun `reads a city whose station is down, and the others`() = runBlocking {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": 3, "sky": "sun"}]""")

        assertEquals(listOf(City("Paris", null), City("Oslo", 3.0)), api.cities())
    }

    @Test
    fun `an HTTP error is a failure`() {
        answer("[]", code = 500)
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        answer("<html>Sign in to the Wi-Fi</html>")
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
    fun `the application requests the machine that runs the emulator`() {
        assertEquals("http://10.0.2.2:8099/cities", CITIES_URL)
    }
}
