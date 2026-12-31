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

/** Runs against a real HTTP server, on a free port of this machine. */
class HttpCitySourceTest {

    private var status = 200
    private var body = "[]"
    private val requests = mutableListOf<String>()

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            requests += "${exchange.requestMethod} ${exchange.requestURI}"
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }

    private val source = HttpCitySource("http://127.0.0.1:${server.address.port}/cities")

    @After
    fun stopServer() = server.stop(0)

    private fun cities() = runBlocking { source.cities() }

    @Test
    fun `url is the one of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }

    @Test
    fun `reads the cities`() {
        body = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Orléans", "temperature": 9, "sky": "sun"}]"""
        assertEquals(listOf(City("Paris", 12.4), City("Orléans", 9.0)), cities())
        assertEquals(listOf("GET /cities"), requests)
    }

    @Test
    fun `an error status is a failure`() {
        status = 500
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `an answer that is not the expected JSON is a failure`() {
        for (answer in listOf("", "<html>", """{"name": "Paris"}""", """[{"name": "Paris"}]""")) {
            body = answer
            assertThrows(answer, IOException::class.java) { cities() }
        }
    }

    @Test
    fun `a stopped server is a failure`() {
        server.stop(0)
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun `reads a city whose station is down, and the other ones`() {
        body = """[{"name": "Paris", "temperature": null, "sky": "rain"}, {"name": "Oslo", "temperature": 3.1, "sky": "sun"}]"""
        assertEquals(listOf(City("Paris", null), City("Oslo", 3.1)), cities())
    }
}
