package com.example.weather

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The whole application, on the JVM, against a local server. */
@RunWith(AndroidJUnit4::class)
@Config(application = MainActivityTest.TestApplication::class, sdk = [26, 36])
class MainActivityTest {

    class TestApplication : WeatherApplication() {
        val server = MockWebServer().apply { start() }
        override val citiesUrl get() = server.url("/cities").toString()
    }

    private val server
        get() = (RuntimeEnvironment.getApplication() as TestApplication).server

    @After
    fun stop() = server.close()

    @Test
    fun `shows the cities, refreshes them, and tells when there is no connection`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": -3.6, "sky": "snow"}]""")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitTexts(activity, "Oslo", "-4 °C", "Paris", "12 °C", "Refresh")

                answer("", code = 500)
                activity.findViewById<View>(R.id.refresh).performClick()
                awaitTexts(activity, "No connection", "Oslo", "-4 °C", "Paris", "12 °C", "Refresh")

                answer("""[{"name": "Paris", "temperature": 13.5, "sky": "sun"}]""")
                activity.findViewById<View>(R.id.refresh).performClick()
                awaitTexts(activity, "Paris", "14 °C", "Refresh")
            }
        }
    }

    @Test
    fun `shows a city whose station is down, also when it is opened again without connection`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}, {"name": "Oslo", "temperature": null, "sky": "snow"}]""")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { awaitTexts(it, "Oslo", "–", "Paris", "12 °C", "Refresh") }
        }

        answer("", code = 500)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { awaitTexts(it, "No connection", "Oslo", "–", "Paris", "12 °C", "Refresh") }
        }
    }

    @Test
    fun `a rotation keeps the cities, without another request`() {
        answer("""[{"name": "Paris", "temperature": 12.4, "sky": "rain"}]""")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { awaitTexts(it, "Paris", "12 °C", "Refresh") }
            scenario.recreate()
            scenario.onActivity { awaitTexts(it, "Paris", "12 °C", "Refresh") }
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun `each edition has its application id, and shows its cities`() {
        answer(
            """[{"name": "Paris", "temperature": 12, "sky": "rain"}, {"name": "Zurich", "temperature": 5, "sky": "rain"},
                {"name": "Oslo", "temperature": -3, "sky": "snow"}, {"name": "Berlin", "temperature": 7, "sky": "sun"}]"""
        )
        answer("""[{"name": "Paris", "temperature": 12, "sky": "rain"}]""")
        val firstCities = arrayOf("Berlin", "7 °C", "Oslo", "-3 °C", "Paris", "12 °C")
        val (applicationId, expected) = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to arrayOf(*firstCities, "Get the paid version for all the cities")
            "paid" -> "com.example.weather.paid" to arrayOf(*firstCities, "Zurich", "5 °C")
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(applicationId, activity.packageName)
                awaitTexts(activity, *expected, "Refresh")

                activity.findViewById<View>(R.id.refresh).performClick()
                awaitTexts(activity, "Paris", "12 °C", "Refresh")
            }
        }
    }

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun awaitTexts(activity: MainActivity, vararg expected: String) {
        val deadline = System.nanoTime() + 10_000_000_000
        val root = activity.findViewById<View>(R.id.root)
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (texts(root) == expected.toList()) return
            Thread.sleep(20)
        }
        fail("Expected ${expected.toList()}, but the screen shows ${texts(root)}")
    }

    /** The visible texts, from top to bottom. */
    private fun texts(view: View): List<String> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is TextView -> listOf(view.text.toString())
        view is RecyclerView -> (0 until view.childCount).map { view.getChildAt(it) }
            .sortedBy { view.getChildAdapterPosition(it) }.flatMap { texts(it) }
        view is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }
}
