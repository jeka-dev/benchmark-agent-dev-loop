package com.example.weather

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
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
        val app = ApplicationProvider.getApplicationContext<WeatherApplication>()
        app.citySource = source
        app.cityStore = FakeCityStore()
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

    @Test
    fun `shows a dash for a city without temperature`() {
        source.succeed(City("Paris", 12.4), City("Berlin", null))

        assertShows("Berlin" to "–", "Paris" to "12 °C")
        assertFalse(noConnectionIsShown())
    }

    @Test
    fun `opened again without connection, shows the last cities and No connection`() {
        source.succeed(City("Paris", 12.4), City("Berlin", null))
        assertShows("Berlin" to "–", "Paris" to "12 °C")

        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        assertEquals(2, source.requests.size)
        source.fail()

        assertShows("Berlin" to "–", "Paris" to "12 °C")
        assertTrue(noConnectionIsShown())
    }

    @Test
    fun `with four cities, the free edition shows three and the text on the paid version, the paid one shows all`() {
        source.succeed(City("Rome", 4.0), City("Paris", 3.0), City("Oslo", 2.0), City("Berlin", 1.0))

        val firstThree = arrayOf("Berlin" to "1 °C", "Oslo" to "2 °C", "Paris" to "3 °C")
        if (BuildConfig.FLAVOR == "free") {
            assertShows(*firstThree, below = "Get the paid version for all the cities")
        } else {
            assertShows(*firstThree, "Rome" to "4 °C")
        }
    }

    @Test
    fun `with three cities, no edition shows the text on the paid version`() {
        source.succeed(City("Paris", 3.0), City("Oslo", 2.0), City("Berlin", 1.0))

        assertShows("Berlin" to "1 °C", "Oslo" to "2 °C", "Paris" to "3 °C")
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

    /**
     * Checks all the rows of the list: the [cities], then the text [below] them, if any.
     * Waits for them, as the list computes its changes in a background thread.
     */
    private fun assertShows(vararg cities: Pair<String, String>, below: String? = null) {
        val expected = cities.map { (name, temperature) -> listOf(name, temperature) } + listOfNotNull(below).map { listOf(it) }
        val deadline = System.nanoTime() + 5_000_000_000
        while (shownRows() != expected && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected, shownRows())
    }

    /** The texts of each row of the list. */
    private fun shownRows(): List<List<String>> = onActivity { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        list.children.map { row ->
            val texts = if (row is ViewGroup) row.children else sequenceOf(row)
            texts.map { (it as TextView).text.toString() }.toList()
        }.toList()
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
