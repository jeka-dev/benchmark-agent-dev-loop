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

class CitiesClientTest {

    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    @Test
    fun `reads the cities`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), fetch())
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
    fun `reads a city whose station is down, with the others`() {
        answer("""[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", null, "rain"), City("Oslo", -3.0, "snow")), fetch())
    }

    @Test
    fun `ignores the fields it does not know`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 3}]""")
        assertEquals(listOf(City("Paris", 12.4, "rain")), fetch())
    }

    @Test
    fun `an error status is a failure`() {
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
        val url = url()
        server.close()
        assertFails(url)
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun url() = server.url("/cities").toString()

    private fun fetch(url: String = url()) = runBlocking { CitiesClient(OkHttpClient(), url).fetch() }

    private fun assertFails(url: String = url()) {
        assertThrows(IOException::class.java) { fetch(url) }
    }
}
