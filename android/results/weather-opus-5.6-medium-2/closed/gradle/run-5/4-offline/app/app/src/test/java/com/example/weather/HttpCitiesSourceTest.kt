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

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun request(client: OkHttpClient = OkHttpClient()): List<City> = runBlocking {
        HttpCitiesSource(server.url("/cities").toString(), client).cities()
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun `reads the cities`() {
        answer(
            """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                {"name": "Évreux", "temperature": -3, "sky": "snow"}]""",
        )

        assertEquals(listOf(City("Paris", 12.4), City("Évreux", -3.0)), request())
        val sent = server.takeRequest()
        assertEquals("GET", sent.method)
        assertEquals("/cities", sent.url.encodedPath)
    }

    @Test
    fun `reads a city whose temperature is null`() {
        answer("""[{"name": "Oslo", "temperature": null, "sky": "snow"}]""")
        assertEquals(listOf(City("Oslo", null)), request())
    }

    @Test
    fun `reads an empty list`() {
        answer("[]")
        assertEquals(emptyList<City>(), request())
    }

    @Test
    fun `an error status is a failure`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        for (body in listOf("", "<html>", "{}", """[{"name": "Paris"}]""")) {
            answer(body)
            assertThrows(body, IOException::class.java) { request() }
        }
    }

    @Test
    fun `an unreachable server is a failure`() {
        val url = server.url("/cities").toString()
        server.close()
        assertThrows(IOException::class.java) {
            runBlocking { HttpCitiesSource(url).cities() }
        }
    }

    @Test
    fun `a server that does not answer is a failure`() {
        server.enqueue(MockResponse.Builder().headersDelay(5, TimeUnit.SECONDS).build())
        val client = OkHttpClient.Builder().callTimeout(200, TimeUnit.MILLISECONDS).build()
        assertThrows(IOException::class.java) { request(client) }
    }
}
