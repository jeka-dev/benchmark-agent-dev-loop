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
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

class TestApplication : WeatherApplication() {
    override val api = FakeWeatherApi()
    override val store = FakeCityStore()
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

    /** The tests run for each edition, with its own BuildConfig. */
    @Test
    fun `each edition has its application id, and shows its cities`() {
        val names = listOf("Athens", "Bern", "Cairo", "Dakar", "Essen")
        val applicationId = ApplicationProvider.getApplicationContext<TestApplication>().packageName
        api.succeed(*names.reversed().map { City(it, 20.0) }.toTypedArray())

        fun rows(names: List<String>) = names.flatMap { listOf(it, "20 °C") }
        when (BuildConfig.FLAVOR) {
            "free" -> {
                assertEquals("com.example.weather.free", applicationId)
                assertEquals(
                    rows(names.take(3)) + "Get the paid version for all the cities" + "Refresh", texts()
                )
                clickRefresh()
                api.succeed(*names.take(3).map { City(it, 20.0) }.toTypedArray())
                assertEquals(rows(names.take(3)) + "Refresh", texts())
            }
            "paid" -> {
                assertEquals("com.example.weather.paid", applicationId)
                assertEquals(rows(names) + "Refresh", texts())
            }
            else -> fail("Unexpected edition: ${BuildConfig.FLAVOR}")
        }
    }

    @Test
    fun `opened again without connection, shows the last cities, even without temperature`() {
        api.succeed(City("Paris", null), City("Oslo", -3.6))
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        api.fail()
        assertEquals(listOf("No connection", "Oslo", "-4 °C", "Paris", "–", "Refresh"), texts())
    }

    @Test
    fun `the cities stay when the device rotates, without another request`() {
        api.succeed(City("Paris", 12.4))
        scenario.recreate()
        assertEquals(listOf("Paris", "12 °C", "Refresh"), texts())
        assertEquals(1, api.requests.size)
    }
}
