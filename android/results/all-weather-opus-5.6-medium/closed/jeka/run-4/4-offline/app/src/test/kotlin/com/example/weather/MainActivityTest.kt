package com.example.weather

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private var requestCount = 0
    private val store = MemoryCityStore()
    private var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }

    private fun onScreen(test: (ActivityScenario<MainActivity>) -> Unit) {
        val application = ApplicationProvider.getApplicationContext<WeatherApplication>()
        application.cityStore = store
        application.citySource = CitySource {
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

    /** Uses the real settings of the edition being built: the tests run once for each. */
    @Test
    fun `the edition shows its cities, and the paid version is only advertised in the free one`() {
        answer = { listOf("Rome", "Paris", "Oslo", "Lyon").map { City(it, 10.0) } }
        val packageName = ApplicationProvider.getApplicationContext<WeatherApplication>().packageName
        val firstThree = arrayOf("Lyon" to "10 °C", "Oslo" to "10 °C", "Paris" to "10 °C")

        onScreen { screen ->
            when (BuildConfig.FLAVOR) {
                "free" -> {
                    assertEquals("com.example.weather.free", packageName)
                    screen.assertShows(error = false, *firstThree)
                    screen.assertAdvertisesPaidVersion(true)
                }
                "paid" -> {
                    assertEquals("com.example.weather.paid", packageName)
                    screen.assertShows(error = false, *firstThree, "Rome" to "10 °C")
                    screen.assertAdvertisesPaidVersion(false)
                }
                else -> fail("Unknown edition: ${BuildConfig.FLAVOR}")
            }
        }
    }

    private fun ActivityScenario<MainActivity>.assertAdvertisesPaidVersion(expected: Boolean) = onActivity {
        val message = it.findViewById<TextView>(R.id.get_paid_version)
        assertEquals("Get the paid version for all the cities", message.text.toString())
        assertEquals(if (expected) View.VISIBLE else View.GONE, message.visibility)
    }

    @Test
    fun `a city whose station is down has a dash, and the others their temperature`() {
        answer = { listOf(City("Paris", 12.4), City("Oslo", null)) }
        onScreen { it.assertShows(error = false, "Oslo" to "–", "Paris" to "12 °C") }
    }

    @Test
    fun `opened again without connection, it shows the last cities and the error`() {
        onScreen { it.assertShows(error = false, "Oslo" to "-4 °C", "Paris" to "12 °C") }

        answer = { throw IOException() }
        onScreen { it.assertShows(error = true, "Oslo" to "-4 °C", "Paris" to "12 °C") }
    }
}
