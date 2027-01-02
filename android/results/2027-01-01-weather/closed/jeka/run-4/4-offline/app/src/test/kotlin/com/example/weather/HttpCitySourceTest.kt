package com.example.weather

import java.io.IOException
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
    private lateinit var source: HttpCitySource

    @Before
    fun start() {
        server.start()
        source = HttpCitySource(OkHttpClient(), server.url("/cities"))
    }

    @After
    fun stop() = server.close()

    @Test
    fun urlIsTheOneOfTheContract() {
        assertEquals("http://10.0.2.2:8099/cities", WeatherApplication.CITIES_URL)
    }

    @Test
    fun readsTheCities() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3, "sky": "snow"}]""")

        assertEquals(listOf(City("Paris", 12.4), City("Oslo", -3.0)), cities())
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/cities", request.url.encodedPath)
    }

    @Test
    fun readsACityWithoutTemperature() {
        answer("""[{"name": "Lyon", "temperature": null, "sky": "sun"}, {"name": "Paris", "temperature": 12.4, "sky": "rain"}]""")
        assertEquals(listOf(City("Lyon", null), City("Paris", 12.4)), cities())
    }

    @Test
    fun readsAnEmptyList() {
        answer("[]")
        assertEquals(emptyList<City>(), cities())
    }

    @Test
    fun httpErrorIsAFailure() {
        answer("[]", code = 500)
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun unexpectedAnswerIsAFailure() {
        answer("<html>")
        assertThrows(IOException::class.java) { cities() }
        answer("""[{"name": "Paris"}]""")
        assertThrows(IOException::class.java) { cities() }
    }

    @Test
    fun unreachableServerIsAFailure() {
        server.close()
        assertThrows(IOException::class.java) { cities() }
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun cities() = runBlocking { source.cities() }
}
