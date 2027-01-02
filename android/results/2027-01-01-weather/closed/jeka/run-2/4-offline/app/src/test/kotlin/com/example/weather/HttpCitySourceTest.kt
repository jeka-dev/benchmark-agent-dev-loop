package com.example.weather

import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test

class HttpCitySourceTest {

    @get:Rule
    val rule = MockWebServerRule()

    private val server get() = rule.server

    private fun fetch() = runBlocking { HttpCitySource(server.url("/cities").toString()).fetch() }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    @Test
    fun urlIsTheOneOfTheContract() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }

    @Test
    fun readsTheCities() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.0, "snow")), fetch())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun ignoresUnknownFields() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain", "wind": 20}]""")

        assertEquals(listOf(City("Paris", 12.4, "rain")), fetch())
    }

    @Test
    fun nullTemperatureIsUnknownAndKeepsTheOtherCities() {
        answer("""[{"name": "Oslo", "temperature": null, "sky": null}, {"name": "Paris", "temperature": 12.4, "sky": "rain"}]""")

        assertEquals(listOf(City("Oslo", null, null), City("Paris", 12.4, "rain")), fetch())
    }

    @Test
    fun httpErrorIsAFailure() {
        answer("[]", code = 500)

        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun unreadableAnswerIsAFailure() {
        answer("<html>")

        assertThrows(IOException::class.java) { fetch() }
    }

    @Test
    fun unreachableServerIsAFailure() {
        val url = server.url("/cities").toString()
        server.close()

        assertThrows(IOException::class.java) { runBlocking { HttpCitySource(url).fetch() } }
    }
}
