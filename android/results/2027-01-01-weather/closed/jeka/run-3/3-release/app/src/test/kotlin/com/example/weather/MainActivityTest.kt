package com.example.weather

import android.os.Looper
import android.widget.Button
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.TimeUnit

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    var requests = 0
    override val citiesSource = CitiesSource { requests++; answer() }
}

@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun ActivityScenario<MainActivity>.rows(): List<String> {
        shadowOf(Looper.getMainLooper()).idle()
        var rows = emptyList<String>()
        onActivity { activity ->
            rows = activity.findViewById<RecyclerView>(R.id.cities).children.map { row ->
                "${row.findViewById<TextView>(R.id.name).text}|${row.findViewById<TextView>(R.id.temperature).text}"
            }.toList()
        }
        return rows
    }

    private fun ActivityScenario<MainActivity>.assertShows(vararg cities: String, noConnection: Boolean = false) {
        // The list computes its changes in a background thread: wait for them
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (rows() != cities.toList() && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(cities.toList(), rows())
        onActivity { activity ->
            val message = activity.findViewById<TextView>(R.id.noConnection)
            assertEquals("No connection", message.text.toString())
            assertEquals(noConnection, message.isVisible)
        }
    }

    private fun ActivityScenario<MainActivity>.refresh() {
        onActivity {
            val button = it.findViewById<Button>(R.id.refresh)
            assertEquals("Refresh", button.layout.text.toString())
            button.performClick()
        }
    }

    @Test
    fun `shows the cities, refreshes them, and tells when there is no connection`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.assertShows("Oslo|-4 °C", "Paris|12 °C")

            app.answer = { throw IOException() }
            screen.refresh()
            screen.assertShows("Oslo|-4 °C", "Paris|12 °C", noConnection = true)

            app.answer = { listOf(City("Paris", 14.0)) }
            screen.refresh()
            screen.assertShows("Paris|14 °C")
        }
    }

    @Test
    fun `a rotation keeps the cities without a new request`() {
        app.answer = { listOf(City("Paris", 12.4)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.assertShows("Paris|12 °C")
            screen.recreate()
            screen.assertShows("Paris|12 °C")
            assertEquals(1, app.requests)
        }
    }

    private fun ActivityScenario<MainActivity>.assertGetPaidVersion(visible: Boolean) = onActivity {
        val text = it.findViewById<TextView>(R.id.getPaidVersion)
        assertEquals("Get the paid version for all the cities", text.text.toString())
        assertEquals(visible, text.isVisible)
    }

    /** The tests run once per edition: each one checks its own rule. */
    @Test
    fun `the free edition shows three cities and the paid one shows all of them`() {
        val four = listOf("Paris", "Zurich", "Oslo", "Athens").map { City(it, 10.0) }
        val firstThree = arrayOf("Athens|10 °C", "Oslo|10 °C", "Paris|10 °C")
        app.answer = { four }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            when (BuildConfig.FLAVOR) {
                "free" -> {
                    assertEquals("com.example.weather.free", app.packageName)
                    screen.assertShows(*firstThree)
                    screen.assertGetPaidVersion(visible = true)
                }
                "paid" -> {
                    assertEquals("com.example.weather.paid", app.packageName)
                    screen.assertShows(*firstThree, "Zurich|10 °C")
                    screen.assertGetPaidVersion(visible = false)
                }
                else -> error("Unknown edition ${BuildConfig.FLAVOR}")
            }

            app.answer = { four.take(3) }
            screen.refresh()
            screen.assertGetPaidVersion(visible = false)
        }
    }
}
