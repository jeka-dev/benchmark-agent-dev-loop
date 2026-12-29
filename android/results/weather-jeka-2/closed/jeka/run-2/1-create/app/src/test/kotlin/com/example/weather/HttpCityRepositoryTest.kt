package com.example.weather

import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class HttpCityRepositoryTest {

    private val server = MockWebServer()
    private lateinit var repository: CityRepository

    @Before
    fun start() {
        server.start()
        repository = HttpCityRepository(server.url("/cities").toString())
    }

    @After
    fun stop() = server.shutdown()

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { repository.cities() } }
    }

    @Test
    fun `reads the cities`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
                    {"name": "Oslo", "temperature": -3, "sky": "snow", "wind": 5}]"""
            )
        )
        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), repository.cities())
        assertEquals("GET /cities HTTP/1.1", server.takeRequest().requestLine)
    }

    @Test
    fun `an HTTP error is a failure`() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("[]"))
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        server.enqueue(MockResponse().setBody("<html></html>"))
        assertFails()
    }

    @Test
    fun `a truncated answer is a failure`() {
        server.enqueue(
            MockResponse().setBody("[]".padEnd(1000)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
        )
        assertFails()
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.shutdown()
        assertFails()
    }
}
