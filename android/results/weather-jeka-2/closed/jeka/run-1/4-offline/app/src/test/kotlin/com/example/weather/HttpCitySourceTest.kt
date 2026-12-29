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

class HttpCitySourceTest {

    private val server = MockWebServer()
    private val client = OkHttpClient.Builder().callTimeout(1, TimeUnit.SECONDS).build()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun request() = runBlocking { HttpCitySource(server.url("/cities").toString(), client).cities() }

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun `the url is the one of the machine running the emulator`() =
        assertEquals("http://10.0.2.2:8099/cities", CITIES_URL)

    @Test
    fun `reads the cities`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), request())
        assertEquals("/cities", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `ignores the fields it does not know`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 5}]""")
        assertEquals(listOf(City("Paris", 12.4, "rain")), request())
    }

    @Test
    fun `an http error is a failure`() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        answer("<html>")
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `a server that does not answer is a failure`() {
        assertThrows(IOException::class.java) { request() }
    }

    @Test
    fun `a stopped server is a failure`() {
        val source = HttpCitySource(server.url("/cities").toString(), client)
        server.close()
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `a station that is down does not hide the other cities`() {
        answer("""[{"name": "Paris", "temperature": null, "sky": null}, {"name": "Lyon"}, {"name": "Oslo", "temperature": -3.6, "sky": "snow"}]""")
        assertEquals(listOf(City("Paris", null, null), City("Lyon", null, null), OSLO), request())
    }
}
