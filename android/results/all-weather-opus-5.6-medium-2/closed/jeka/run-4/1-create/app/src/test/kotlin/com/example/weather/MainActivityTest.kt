package com.example.weather

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

class TestApplication : WeatherApplication() {
    override val api = FakeWeatherApi()
}

/** The screen, on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val api get() = ApplicationProvider.getApplicationContext<TestApplication>().api
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun start() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() = scenario.close()

    /** The visible texts, from top to bottom. */
    private fun texts(): List<String> {
        // DiffUtil compares the lists in a background thread
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        lateinit var texts: List<String>
        scenario.onActivity { texts = textsOf(it.findViewById(R.id.root)) }
        return texts
    }

    private fun textsOf(view: View): List<String> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is TextView -> listOf(view.text.toString())
        view is ViewGroup -> view.children.flatMap { textsOf(it) }.toList()
        else -> emptyList()
    }

    private fun clickRefresh() {
        scenario.onActivity { it.findViewById<View>(R.id.refresh).performClick() }
    }

    @Test
    fun `shows the cities, then no connection above them, until a request succeeds`() {
        assertEquals(listOf("Refresh"), texts())

        api.succeed(City("Paris", 12.4), City("Oslo", -3.6))
        assertEquals(listOf("Oslo", "-4 °C", "Paris", "12 °C", "Refresh"), texts())

        clickRefresh()
        assertEquals(2, api.requests.size)
        api.fail()
        assertEquals(listOf("No connection", "Oslo", "-4 °C", "Paris", "12 °C", "Refresh"), texts())

        clickRefresh()
        api.succeed(City("Paris", 14.0))
        assertEquals(listOf("Paris", "14 °C", "Refresh"), texts())
    }

    @Test
    fun `the cities stay when the device rotates, without another request`() {
        api.succeed(City("Paris", 12.4))
        scenario.recreate()
        assertEquals(listOf("Paris", "12 °C", "Refresh"), texts())
        assertEquals(1, api.requests.size)
    }
}
