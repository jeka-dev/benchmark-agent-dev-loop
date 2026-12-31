package com.example.weather

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class HttpCitySourceTest {

    @get:Rule
    val server = MockWebServer()

    private fun request() = runBlocking {
        HttpCitySource(OkHttpClient(), server.url("/cities")).cities()
    }

    private fun assertFails(response: MockResponse) {
        server.enqueue(response)
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `reads the cities`() {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Évora", "temperature": 21, "sky": "sun"}]"""
            )
        )
        assertEquals(listOf(City("Paris", 12.4), City("Évora", 21.0)), request())
        val sent = server.takeRequest()
        assertEquals("GET", sent.method)
        assertEquals("/cities", sent.path)
    }

    @Test
    fun `reads a city whose station is down`() {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Oslo", "temperature": null, "sky": "snow"}]"""
            )
        )
        assertEquals(listOf(City("Paris", 12.4), City("Oslo", null)), request())
    }

    @Test
    fun `reads an empty list`() {
        server.enqueue(MockResponse().setBody("[]"))
        assertEquals(emptyList<City>(), request())
    }

    @Test
    fun `HTTP error is a failure`() = assertFails(MockResponse().setResponseCode(500).setBody("[]"))

    @Test
    fun `unreadable answer is a failure`() = assertFails(MockResponse().setBody("<html>"))

    @Test
    fun `city without temperature is a failure`() =
        assertFails(MockResponse().setBody("""[{"name": "Paris"}]"""))

    @Test
    fun `answer cut in the middle is a failure`() = assertFails(
        MockResponse().setBody("[" + " ".repeat(10_000) + "]")
            .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
    )

    @Test
    fun `unreachable server is a failure`() {
        val url = server.url("/cities")
        server.shutdown()
        assertThrows(IOException::class.java) {
            runBlocking { HttpCitySource(OkHttpClient(), url).cities() }
        }
    }
}
