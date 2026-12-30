package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {

    private val source = FakeCitySource()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        ApplicationProvider.getApplicationContext<WeatherApplication>().citySource = source
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() = scenario.close()

    @Test
    fun `shows the cities in alphabetical order, with their rounded temperature`() {
        source.succeed(City("Paris", 12.4), City("Berlin", -3.6))

        assertShows("Berlin" to "-4 °C", "Paris" to "12 °C")
        assertFalse(noConnectionIsShown())
    }

    @Test
    fun `the button Refresh requests the cities again`() {
        source.succeed(City("Paris", 12.4))
        clickRefresh()
        source.succeed(City("Paris", 15.0))

        assertEquals(2, source.requests.size)
        assertShows("Paris" to "15 °C")
    }

    @Test
    fun `shows No connection until a request succeeds, and keeps the cities`() {
        source.succeed(City("Paris", 12.4))
        clickRefresh()
        source.fail()
        assertTrue(noConnectionIsShown())
        assertShows("Paris" to "12 °C")

        clickRefresh()
        source.succeed(City("Paris", 12.4))
        assertFalse(noConnectionIsShown())
    }

    @Test
    fun `keeps the cities when the screen is recreated, without a new request`() {
        source.succeed(City("Paris", 12.4))
        assertShows("Paris" to "12 °C")
        scenario.recreate()

        assertShows("Paris" to "12 °C")
        assertEquals(1, source.requests.size)
    }

    private fun clickRefresh() = onActivity { activity ->
        val button = activity.findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
    }

    private fun noConnectionIsShown() = onActivity { activity ->
        val message = activity.findViewById<TextView>(R.id.no_connection)
        assertEquals("No connection", message.text.toString())
        message.visibility == View.VISIBLE
    }

    /** Waits, as the list computes its changes in a background thread. */
    private fun assertShows(vararg expected: Pair<String, String>) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (shownCities() != expected.toList() && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected.toList(), shownCities())
    }

    private fun shownCities() = onActivity { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map { list.getChildAt(it) }.map { row ->
            row.findViewById<TextView>(R.id.city_name).text.toString() to
                row.findViewById<TextView>(R.id.city_temperature).text.toString()
        }
    }

    /** Runs [block] once the pending work of the main thread is done. */
    private fun <T : Any> onActivity(block: (MainActivity) -> T): T {
        lateinit var result: T
        shadowOf(Looper.getMainLooper()).idle()
        scenario.onActivity { result = block(it) }
        shadowOf(Looper.getMainLooper()).idle()
        return result
    }
}
