package com.example.weather

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private var requestCount = 0
    private var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }

    private fun onScreen(test: (ActivityScenario<MainActivity>) -> Unit) {
        ApplicationProvider.getApplicationContext<WeatherApplication>().citySource = CitySource {
            requestCount++
            answer()
        }
        ActivityScenario.launch(MainActivity::class.java).use(test)
    }

    private fun ActivityScenario<MainActivity>.refresh() = onActivity {
        val button = it.findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
    }

    private fun ActivityScenario<MainActivity>.assertShows(error: Boolean, vararg rows: Pair<String, String>) =
        onActivity { activity ->
            shadowOf(activity.mainLooper).idle()
            val list = activity.findViewById<RecyclerView>(R.id.cities)
            val shown = (0 until list.childCount).map { list.getChildAt(it) }.map {
                it.findViewById<TextView>(R.id.name).text.toString() to
                    it.findViewById<TextView>(R.id.temperature).text.toString()
            }
            assertEquals(rows.toList(), shown)
            val message = activity.findViewById<TextView>(R.id.error)
            assertEquals("No connection", message.text.toString())
            assertEquals(if (error) View.VISIBLE else View.GONE, message.visibility)
        }

    @Test
    fun `shows the cities, then the failure, then the new cities`() = onScreen { screen ->
        screen.assertShows(error = false, "Oslo" to "-4 °C", "Paris" to "12 °C")

        answer = { throw IOException() }
        screen.refresh()
        screen.assertShows(error = true, "Oslo" to "-4 °C", "Paris" to "12 °C")

        answer = { listOf(City("Rome", 20.5)) }
        screen.refresh()
        screen.assertShows(error = false, "Rome" to "21 °C")
        assertEquals(3, requestCount)
    }

    @Test
    fun `a rotation keeps the cities without a new request`() = onScreen { screen ->
        screen.recreate()

        screen.assertShows(error = false, "Oslo" to "-4 °C", "Paris" to "12 °C")
        assertEquals(1, requestCount)
    }
}
