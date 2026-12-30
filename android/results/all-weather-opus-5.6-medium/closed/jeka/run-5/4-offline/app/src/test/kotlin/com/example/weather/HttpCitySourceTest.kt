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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class) // The Android version of OkHttp needs Android classes
class HttpCitySourceTest {

    private val server = MockWebServer()
    private lateinit var source: CitySource

    @Before
    fun start() {
        server.start()
        source = HttpCitySource(server.url("/cities").toString())
    }

    @After
    fun stop() = server.close()

    @Test
    fun `gets the cities`() {
        server.enqueue(MockResponse(body = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}]"""))

        assertEquals(listOf(City("Paris", 12.4)), runBlocking { source.fetch() })

        val request = server.takeRequest()
        assertEquals("GET /cities", "${request.method} ${request.url.encodedPath}")
    }

    @Test
    fun `fails on an HTTP error, even with cities in its body`() {
        server.enqueue(MockResponse(code = 500, body = "[]"))
        assertFetchFails()
    }

    @Test
    fun `fails when the answer is not a list of cities`() {
        server.enqueue(MockResponse(body = "<html>"))
        assertFetchFails()
    }

    @Test
    fun `fails when the server is down`() {
        server.close()
        assertFetchFails()
    }

    private fun assertFetchFails() {
        assertThrows(IOException::class.java) { runBlocking { source.fetch() } }
    }
}
