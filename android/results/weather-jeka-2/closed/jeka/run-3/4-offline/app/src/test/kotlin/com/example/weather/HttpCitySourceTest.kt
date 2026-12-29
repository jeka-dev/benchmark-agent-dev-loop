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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Against a real HTTP server, on this machine. */
@RunWith(RobolectricTestRunner::class)
class HttpCitySourceTest {

    private lateinit var server: HttpServer
    private var status = 200
    private var body = "[]"
    private val requests = mutableListOf<String>()

    @Before
    fun start() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            requests += "${exchange.requestMethod} ${exchange.requestURI}"
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    private fun fetch() = runBlocking {
        HttpCitySource(url = "http://127.0.0.1:${server.address.port}/cities").fetch()
    }

    @Test
    fun `default address is the machine running the emulator`() {
        assertEquals("http://10.0.2.2:8099/cities", CITIES_URL)
    }

    @Test
    fun `cities are requested and read`() {
        body = """[{"name": "Málaga", "temperature": 21.7, "sky": "sun"}]"""
        assertEquals(listOf(City("Málaga", 21.7)), fetch())
        assertEquals(listOf("GET /cities"), requests)
    }

    @Test
    fun `HTTP error is a failure`() {
        status = 500
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `unreadable answer is a failure`() {
        body = "<html>"
        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun `unreachable server is a failure`() {
        server.stop(0)
        assertThrows(IOException::class.java) { fetch() }
    }
}
