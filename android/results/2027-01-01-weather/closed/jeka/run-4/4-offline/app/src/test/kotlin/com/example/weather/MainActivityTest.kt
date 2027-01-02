package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The screen itself, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = MainActivityTest.TestApplication::class, sdk = [36])
class MainActivityTest {

    class TestApplication : WeatherApplication() {
        var answer: () -> List<City> = { emptyList() }
        var requests = 0
        override val citySource = CitySource {
            requests++
            answer()
        }
    }

    private val app get() = ApplicationProvider.getApplicationContext<TestApplication>()

    @Before
    fun answerCities() {
        app.answer = { listOf(City("Paris", 12.4), City("Lyon", 15.6)) }
    }

    @Test
    fun showsTheCities() = onScreen { activity ->
        assertEquals(listOf("Lyon" to "16 °C", "Paris" to "12 °C"), activity.rows())
        assertEquals(View.GONE, activity.error().visibility)
    }

    @Test
    fun refreshButtonRequestsTheCitiesAgain() = onScreen { activity ->
        val button = activity.findViewById<Button>(R.id.refresh)
        // The text as drawn: the theme puts buttons in capitals by default
        assertEquals("Refresh", button.layout.text.toString())

        app.answer = { listOf(City("Oslo", -3.0)) }
        activity.refresh()
        assertEquals(listOf("Oslo" to "-3 °C"), activity.rows())
    }

    @Test
    fun noConnectionIsShownUntilARequestSucceeds() = onScreen { activity ->
        val cities = app.answer
        app.answer = { throw IOException() }
        activity.refresh()
        assertEquals(View.VISIBLE, activity.error().visibility)
        assertEquals("No connection", activity.error().text.toString())
        assertEquals(listOf("Lyon" to "16 °C", "Paris" to "12 °C"), activity.rows())

        app.answer = cities
        activity.refresh()
        assertEquals(View.GONE, activity.error().visibility)
    }

    @Test
    fun rotationKeepsTheCitiesWithoutANewRequest() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { activity ->
                settle()
                assertEquals(2, activity.rows().size)
                assertEquals(1, app.requests)
            }
        }
    }

    /** Runs for each edition, with its own settings. */
    @Test
    fun editionShowsItsCities() = onScreen { activity ->
        val text = "Get the paid version for all the cities"
        app.answer = { listOf("E", "D", "C", "B", "A").map { City(it, 10.0) } }
        activity.refresh()
        when (BuildConfig.FLAVOR) {
            "free" -> {
                assertEquals("com.example.weather.free", app.packageName)
                assertEquals(listOf("A", "B", "C", text), activity.lines())
            }
            "paid" -> {
                assertEquals("com.example.weather.paid", app.packageName)
                assertEquals(listOf("A", "B", "C", "D", "E"), activity.lines())
            }
            else -> fail("Unknown edition: ${BuildConfig.FLAVOR}")
        }

        app.answer = { listOf("C", "B", "A").map { City(it, 10.0) } }
        activity.refresh()
        assertEquals(listOf("A", "B", "C"), activity.lines())
    }

    @Test
    fun unknownTemperatureIsAnEnDash() {
        app.answer = { listOf(City("Paris", 12.4), City("Lyon", null)) }
        onScreen { activity ->
            assertEquals(listOf("Lyon" to "\u2013", "Paris" to "12 °C"), activity.rows())
        }
    }

    @Test
    fun lastCitiesAreShownWhenOpenedWithoutConnection() {
        onScreen { }
        app.answer = { throw IOException() }
        onScreen { activity ->
            assertEquals(listOf("Lyon" to "16 °C", "Paris" to "12 °C"), activity.rows())
            assertEquals(View.VISIBLE, activity.error().visibility)
        }
    }

    private fun onScreen(test: (MainActivity) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                settle()
                test(activity)
            }
        }
    }

    private fun MainActivity.refresh() {
        findViewById<Button>(R.id.refresh).performClick()
        settle()
    }

    private fun MainActivity.error() = findViewById<TextView>(R.id.error)

    private fun MainActivity.rows(): List<Pair<String, String>> {
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.adapter!!.itemCount).map { position ->
            val row = list.findViewHolderForAdapterPosition(position)!!.itemView
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    /** The name of each city, then the text below them, if any. */
    private fun MainActivity.lines(): List<String> {
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.adapter!!.itemCount).map { position ->
            val row = list.findViewHolderForAdapterPosition(position)!!.itemView
            (row as? TextView ?: row.findViewById(R.id.name)).text.toString()
        }
    }

    /** Runs what is pending on the main thread, including the results of the background threads: saved cities, list differences. */
    private fun settle() = repeat(10) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(40)
    }
}
