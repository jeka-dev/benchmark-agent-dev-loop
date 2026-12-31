package com.example.weather

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Real HTTP requests, to a server that gives one canned answer. */
class HttpWeatherSourceTest {

    private val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val source = HttpWeatherSource("http://127.0.0.1:${server.localPort}/cities")

    @Volatile
    private var requestLine: String? = null

    @After
    fun tearDown() = server.close()

    private fun answer(body: String, status: String = "200 OK") {
        thread(isDaemon = true) {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader()
                requestLine = reader.readLine()
                while (!reader.readLine().isNullOrEmpty()) Unit
                val bytes = body.toByteArray()
                val head = "HTTP/1.1 $status\r\nContent-Type: application/json\r\n" +
                    "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().run { write(head.toByteArray() + bytes); flush() }
            }
        }
    }

    private fun assertFails() {
        assertThrows(IOException::class.java) { runBlocking { source.cities() } }
    }

    @Test
    fun `address is the one of the machine running the emulator`() {
        assertEquals("http://10.0.2.2:8099/cities", HttpWeatherSource.CITIES_URL)
    }

    @Test
    fun `reads the cities, ignoring unknown fields`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"},
            {"name": "Málaga", "temperature": 25, "sky": "sun", "wind": 3}]""")

        assertEquals(
            listOf(City("Paris", 12.4, "rain"), City("Málaga", 25.0, "sun")),
            runBlocking { source.cities() },
        )
        assertEquals("GET /cities HTTP/1.1", requestLine)
    }

    @Test
    fun `HTTP error is a failure`() {
        answer("[]", status = "500 Internal Server Error")
        assertFails()
    }

    @Test
    fun `answer that is not the expected JSON is a failure`() {
        answer("<html>")
        assertFails()
    }

    @Test
    fun `server that is stopped is a failure`() {
        server.close()
        assertFails()
    }

    @Test
    fun `city whose station is down has no temperature, and doesn't prevent from reading the others`() {
        answer("""[{"name": "Bern", "temperature": null, "sky": null}, {"name": "Paris", "temperature": 12.4, "sky": "rain"}]""")

        assertEquals(listOf(City("Bern", null), City("Paris", 12.4, "rain")), runBlocking { source.cities() })
    }
}
