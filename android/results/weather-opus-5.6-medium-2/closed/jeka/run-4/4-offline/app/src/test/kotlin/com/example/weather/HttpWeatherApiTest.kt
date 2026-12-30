package com.example.weather

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric is needed by the Android edition of OkHttp. */
@RunWith(RobolectricTestRunner::class)
class HttpWeatherApiTest {

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val api = HttpWeatherApi("http://127.0.0.1:${server.address.port}/cities")

    @After
    fun stop() = server.stop(0)

    private fun answer(status: Int, body: String) {
        server.createContext("/cities") { exchange ->
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { api.cities() } }
    }

    @Test
    fun `requests the url of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", CITIES_URL)
    }

    @Test
    fun `reads the cities`() {
        answer(200, """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Évry", "temperature": -3}]""")
        assertEquals(listOf(City("Paris", 12.4), City("Évry", -3.0)), runBlocking { api.cities() })
    }

    @Test
    fun `an error status is a failure`() {
        answer(500, "[]")
        assertFails()
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        answer(200, "<html></html>")
        assertFails()
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.start()
        server.stop(0)
        assertFails()
    }

    @Test
    fun `a city whose station is down has no temperature, and the others keep theirs`() {
        answer(200, """[{"name": "Brest", "temperature": null, "sky": "rain"}, {"name": "Paris", "temperature": 12.4}]""")
        assertEquals(listOf(City("Brest", null), City("Paris", 12.4)), runBlocking { api.cities() })
    }
}
