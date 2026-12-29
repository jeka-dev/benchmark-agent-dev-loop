package com.example.weather

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress

/** Runs against a real HTTP server, on a free port of this machine. */
class HttpCitiesSourceTest {

    private lateinit var server: HttpServer
    private lateinit var source: HttpCitiesSource
    private var status = 200
    private var answer = "[]"

    @Before
    fun startServer() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/cities") { exchange ->
            val bytes = answer.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        source = HttpCitiesSource("http://127.0.0.1:${server.address.port}/cities")
    }

    @After
    fun stopServer() = server.stop(0)

    @Test
    fun readsTheCities() {
        answer = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Évry", "temperature": -3, "sky": "snow"}]"""

        assertEquals(listOf(City("Paris", 12.4), City("Évry", -3.0)), runBlocking { source.cities() })
    }

    @Test
    fun aCityWithoutTemperatureIsKept() {
        answer = """[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Rome"}, {"name": "Oslo", "temperature": -3}]"""

        assertEquals(
            listOf(City("Paris", null), City("Rome", null), City("Oslo", -3.0)),
            runBlocking { source.cities() },
        )
    }

    @Test
    fun anErrorStatusIsAFailure() {
        status = 500
        assertFails()
    }

    @Test
    fun anUnreadableAnswerIsAFailure() {
        answer = "<html>"
        assertFails()
    }

    @Test
    fun anUnreachableServerIsAFailure() {
        server.stop(0)
        assertFails()
    }

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }
}
