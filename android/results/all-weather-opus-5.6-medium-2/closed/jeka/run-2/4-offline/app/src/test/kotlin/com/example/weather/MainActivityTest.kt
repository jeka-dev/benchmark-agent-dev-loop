package com.example.weather

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class TestApplication : WeatherApplication() {
    var requestCount = 0

    /** `null` when the server can't be reached. */
    var answer: List<City>? = null

    override val cityStore = MemoryCityStore()

    override val weatherSource = WeatherSource {
        requestCount++
        answer ?: throw IOException()
    }
}

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val application get() = RuntimeEnvironment.getApplication() as TestApplication
    private val scenarios = mutableListOf<ActivityScenario<MainActivity>>()

    @After
    fun tearDown() = scenarios.forEach { it.close() }

    private fun start(answer: List<City>?): ActivityScenario<MainActivity> {
        application.answer = answer
        return ActivityScenario.launch(MainActivity::class.java).also { scenarios += it }
    }

    private fun ActivityScenario<MainActivity>.refresh(answer: List<City>?) {
        application.answer = answer
        onActivity { it.findViewById<Button>(R.id.refresh).performClick() }
    }

    /** The texts of each row. */
    private fun ActivityScenario<MainActivity>.rows(): List<List<String>> {
        var rows = emptyList<List<String>>()
        // The differences between two lists are computed in the background
        repeat(20) { Thread.sleep(10); shadowOf(Looper.getMainLooper()).idle() }
        onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.cities)
            rows = (0 until list.childCount).map { row ->
                val views = list.getChildAt(row)
                if (views is TextView) return@map listOf(views.text.toString())
                views as ViewGroup
                (0 until views.childCount).map { (views.getChildAt(it) as TextView).text.toString() }
            }
        }
        return rows
    }

    private fun ActivityScenario<MainActivity>.showsNoConnection(): Boolean {
        var shown = false
        shadowOf(Looper.getMainLooper()).idle()
        onActivity {
            val view = it.findViewById<TextView>(R.id.no_connection)
            assertEquals("No connection", view.text.toString())
            shown = view.visibility == View.VISIBLE
        }
        return shown
    }

    @Test
    fun `shows the cities in alphabetical order, with their temperature`() {
        val screen = start(listOf(City("Paris", 12.4), City("Athens", 24.6)))

        assertEquals(listOf(listOf("Athens", "25 °C"), listOf("Paris", "12 °C")), screen.rows())
        assertFalse(screen.showsNoConnection())
    }

    @Test
    fun `button Refresh requests the cities again`() {
        val screen = start(listOf(City("Paris", 12.4)))
        screen.onActivity {
            val button = it.findViewById<Button>(R.id.refresh)
            // As it is drawn: some themes put it in upper case
            assertEquals("Refresh", button.layout.text.toString())
        }

        screen.refresh(listOf(City("Paris", 14.0)))

        assertEquals(listOf(listOf("Paris", "14 °C")), screen.rows())
        assertEquals(2, application.requestCount)
    }

    @Test
    fun `failure keeps the cities on screen, until a request succeeds`() {
        val screen = start(listOf(City("Paris", 12.4)))

        screen.refresh(null)
        assertTrue(screen.showsNoConnection())
        assertEquals(listOf(listOf("Paris", "12 °C")), screen.rows())

        screen.refresh(listOf(City("Oslo", -3.0)))
        assertFalse(screen.showsNoConnection())
        assertEquals(listOf(listOf("Oslo", "-3 °C")), screen.rows())
    }

    @Test
    fun `rotation keeps the cities, without a new request`() {
        val screen = start(listOf(City("Paris", 12.4)))

        screen.recreate()

        assertEquals(listOf(listOf("Paris", "12 °C")), screen.rows())
        assertEquals(1, application.requestCount)
    }

    /** The tests run once per edition: this one checks the edition being built. */
    @Test
    fun `edition shows its cities, and the free one mentions the paid one below them`() {
        val screen = start(listOf("Paris", "Oslo", "Bern", "Athens").map { City(it, 10.0) })

        val firstThree = listOf("Athens", "Bern", "Oslo").map { listOf(it, "10 °C") }
        val (id, rows) = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to
                firstThree + listOf(listOf("Get the paid version for all the cities"))
            "paid" -> "com.example.weather.paid" to firstThree + listOf(listOf("Paris", "10 °C"))
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(id, application.packageName)
        assertEquals(rows, screen.rows())

        screen.refresh(listOf(City("Paris", 10.0)))
        assertEquals(listOf(listOf("Paris", "10 °C")), screen.rows())
    }

    @Test
    fun `city whose station is down is shown with an en dash`() {
        val screen = start(listOf(City("Paris", 12.4), City("Bern", null)))

        assertEquals(listOf(listOf("Bern", "\u2013"), listOf("Paris", "12 °C")), screen.rows())
        assertFalse(screen.showsNoConnection())
    }

    @Test
    fun `opened without connection, shows the last cities received`() {
        start(listOf(City("Paris", 12.4))).close()

        val screen = start(null)

        assertEquals(listOf(listOf("Paris", "12 °C")), screen.rows())
        assertTrue(screen.showsNoConnection())
    }
}
