package com.example.weather

import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test

class HttpCitySourceTest {

    @get:Rule
    val server = MockWebServer()

    private fun cities() = runBlocking { HttpCitySource(server.url("/cities").toString()).cities() }

    private fun assertFails(response: MockResponse) {
        server.enqueue(response)
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `reads the cities`() {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Oslo", "temperature": -3, "sky": "snow", "wind": 5}]"""
            )
        )

        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), cities())
        val request = server.takeRequest()
        assertEquals("GET /cities HTTP/1.1", request.requestLine)
    }

    @Test
    fun `fails on an HTTP error`() = assertFails(MockResponse().setResponseCode(500).setBody("[]"))

    @Test
    fun `fails on an answer that is not the expected JSON`() = assertFails(MockResponse().setBody("<html>"))

    @Test
    fun `fails when the connection is cut during the answer`() = assertFails(
        MockResponse().setBody("[]".padEnd(10_000)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
    )

    @Test
    fun `fails when the server is down`() {
        server.shutdown()
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `reads a city whose station is down, and the others`() {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Lyon", "sky": "sun"},
                    {"name": "Oslo", "temperature": -3, "sky": "snow"}]"""
            )
        )

        assertEquals(
            listOf(City("Paris", null, "rain"), City("Lyon", null, "sun"), City("Oslo", -3.0, "snow")),
            cities(),
        )
    }
}
