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
}
