package com.example.weather

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    override val citySource = CitySource { answer() }
}

/** The real screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [26, 36])
class MainActivityTest {

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun View.visibleTexts(): List<String> = when {
        visibility != View.VISIBLE -> emptyList()
        this is TextView -> listOf(layout.text.toString()) // as drawn, after textAllCaps
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).visibleTexts() }
        else -> emptyList()
    }

    private fun ActivityScenario<MainActivity>.texts(): List<String> {
        shadowOf(Looper.getMainLooper()).idle()
        lateinit var texts: List<String>
        onActivity { texts = it.findViewById<View>(R.id.root).visibleTexts() }
        return texts
    }

    /** Waits, as the list computes its changes on a background thread. */
    private fun ActivityScenario<MainActivity>.assertShows(expected: List<String>) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (texts() != expected && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected, texts())
    }

    private fun ActivityScenario<MainActivity>.refresh() {
        onActivity { it.findViewById<View>(R.id.refresh).performClick() }
    }

    @Test
    fun `shows the cities, and refreshes them`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.0)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.assertShows(listOf("Oslo", "-3 °C", "Paris", "12 °C", "Refresh"))

            app.answer = { throw IOException() }
            screen.refresh()
            screen.assertShows(listOf("No connection", "Oslo", "-3 °C", "Paris", "12 °C", "Refresh"))

            screen.recreate()
            screen.assertShows(listOf("No connection", "Oslo", "-3 °C", "Paris", "12 °C", "Refresh"))

            app.answer = { listOf(City("Rome", 20.5)) }
            screen.refresh()
            screen.assertShows(listOf("Rome", "21 °C", "Refresh"))
        }
    }

    /** Runs for each edition, with its own expectation. */
    @Test
    fun `shows the cities of the edition`() {
        val three = listOf("Berlin", "1 °C", "Oslo", "2 °C", "Paris", "3 °C")
        val (id, expected) = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to three + "Get the paid version for all the cities"
            "paid" -> "com.example.weather.paid" to three + listOf("Rome", "4 °C")
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(id, BuildConfig.APPLICATION_ID)

        app.answer = { listOf(City("Rome", 4.0), City("Paris", 3.0), City("Oslo", 2.0), City("Berlin", 1.0)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.assertShows(expected + "Refresh")

            app.answer = { listOf(City("Paris", 3.0), City("Oslo", 2.0), City("Berlin", 1.0)) }
            screen.refresh()
            screen.assertShows(three + "Refresh")
        }
    }

    @Test
    fun `shows the last cities received when opened without connection`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", null)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.assertShows(listOf("Oslo", "\u2013", "Paris", "12 °C", "Refresh"))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (!File(app.filesDir, "cities.json").exists() && System.nanoTime() < deadline) Thread.sleep(10)
        }

        // A new screen, with nothing kept in memory
        app.answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.assertShows(listOf("No connection", "Oslo", "\u2013", "Paris", "12 °C", "Refresh"))
        }
    }
}
