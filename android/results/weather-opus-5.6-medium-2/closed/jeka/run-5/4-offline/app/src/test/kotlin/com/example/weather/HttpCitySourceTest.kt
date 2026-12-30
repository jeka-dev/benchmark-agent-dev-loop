package com.example.weather

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class HttpCitySourceTest {

    private lateinit var server: HttpServer
    private var status = 200
    private var answer = "[]"
    private val requests = mutableListOf<String>()

    @Before
    fun startServer() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            requests += "${exchange.requestMethod} ${exchange.requestURI}"
            val body = answer.toByteArray()
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
    }

    @After
    fun stopServer() = server.stop(0)

    private fun fetch() = runBlocking {
        HttpCitySource("http://127.0.0.1:${server.address.port}/cities").fetch()
    }

    @Test
    fun `reads the cities`() {
        answer = """[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Málaga", "temperature": 25, "sky": "sun"}]"""
        assertEquals(listOf(City("Paris", 12.4), City("Málaga", 25.0)), fetch())
        assertEquals(listOf("GET /cities"), requests)
    }

    @Test
    fun `reads a city without temperature, and the others`() {
        answer = """[{"name": "Oslo", "temperature": null, "sky": "snow"}, {"name": "Rome", "sky": "sun"}, {"name": "Paris", "temperature": 12.4, "sky": "rain"}]"""
        assertEquals(listOf(City("Oslo", null), City("Rome", null), City("Paris", 12.4)), fetch())
    }

    @Test
    fun `an HTTP error is a failure`() {
        status = 500
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `an unreadable answer is a failure`() {
        answer = "<html>"
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `an unreachable server is a failure`() {
        server.stop(0)
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `the application requests the URL of the contract`() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }
}
