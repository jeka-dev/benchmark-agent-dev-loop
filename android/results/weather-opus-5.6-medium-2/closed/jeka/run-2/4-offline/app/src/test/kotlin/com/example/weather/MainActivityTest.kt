package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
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

class TestApplication : WeatherApplication() {
    override val citiesSource = FakeCitiesSource()
}

/** The real screen, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val source = ApplicationProvider.getApplicationContext<TestApplication>().citiesSource
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() = scenario.close()

    private fun <T> onScreen(read: (MainActivity) -> T): T {
        shadowOf(Looper.getMainLooper()).idle()
        var result: Result<T>? = null
        scenario.onActivity { result = runCatching { read(it) } }
        return result!!.getOrThrow()
    }

    /** Files and list changes are handled on other threads: waits for the expected value. */
    private fun <T> assertSoon(expected: T, read: () -> T) {
        val end = System.nanoTime() + 10_000_000_000
        while (read() != expected && System.nanoTime() < end) Thread.sleep(10)
        assertEquals(expected, read())
    }

    private fun waitForRequest(number: Int) = assertSoon(number) { onScreen { source.requests.size } }

    private fun rows() = onScreen { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map { list.getChildAt(it) }.map { row ->
            if (row.id == R.id.paid_version) {
                (row as TextView).text.toString() to ""
            } else {
                row.findViewById<TextView>(R.id.name).text.toString() to
                    row.findViewById<TextView>(R.id.temperature).text.toString()
            }
        }
    }

    private fun noConnection() = onScreen {
        val view = it.findViewById<TextView>(R.id.no_connection)
        assertEquals("No connection", view.text.toString())
        view.visibility == View.VISIBLE
    }

    private fun refresh() = onScreen {
        val button = it.findViewById<Button>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
    }

    @Test
    fun `shows the cities, then keeps them during a failure`() {
        waitForRequest(1)
        source.succeed(City("Paris", 12.4), City("Berlin", 6.5))
        val expected = listOf("Berlin" to "7 °C", "Paris" to "12 °C")
        assertSoon(expected) { rows() }
        assertSoon(false) { noConnection() }

        refresh()
        waitForRequest(2)
        source.fail()
        assertSoon(true) { noConnection() }
        assertSoon(expected) { rows() }

        refresh()
        waitForRequest(3)
        source.succeed(City("Oslo", -3.0))
        assertSoon(false) { noConnection() }
        assertSoon(listOf("Oslo" to "-3 °C")) { rows() }
    }

    @Test
    fun `a rotation keeps the cities, without a new request`() {
        waitForRequest(1)
        source.succeed(City("Paris", 12.4))

        scenario.recreate()

        assertSoon(listOf("Paris" to "12 °C")) { rows() }
        assertEquals(1, source.requests.size)
    }

    /** Runs for each edition, with its own configuration. */
    @Test
    fun `the free edition shows three cities and the paid version text, the paid one all the cities`() {
        waitForRequest(1)
        source.succeed(City("Rome", 21.0), City("Paris", 12.0), City("Berlin", 7.0), City("Oslo", -3.0))

        val firstThree = listOf("Berlin" to "7 °C", "Oslo" to "-3 °C", "Paris" to "12 °C")
        val (applicationId, expected) = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to
                firstThree + ("Get the paid version for all the cities" to "")
            "paid" -> "com.example.weather.paid" to firstThree + ("Rome" to "21 °C")
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(applicationId, BuildConfig.APPLICATION_ID)
        assertSoon(expected) { rows() }
    }

    @Test
    fun `three cities are shown without the paid version text in both editions`() {
        waitForRequest(1)
        source.succeed(City("Paris", 12.0), City("Berlin", 7.0), City("Oslo", -3.0))

        assertSoon(listOf("Berlin" to "7 °C", "Oslo" to "-3 °C", "Paris" to "12 °C")) { rows() }
    }

    @Test
    fun `opened again without connection, shows the last cities received`() {
        waitForRequest(1)
        source.succeed(City("Paris", 12.4), City("Berlin", null))
        val expected = listOf("Berlin" to "–", "Paris" to "12 °C")
        assertSoon(expected) { rows() }

        scenario.close()
        launch()
        waitForRequest(2)
        source.fail()

        assertSoon(true) { noConnection() }
        assertSoon(expected) { rows() }
    }
}
