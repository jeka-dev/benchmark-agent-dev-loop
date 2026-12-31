package com.example.weather

import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

class FakeWeatherApp : WeatherApp() {
    var requests = 0
    var answer: () -> List<City> = { emptyList() }
    override val cityStore = FakeCityStore()
    override val citySource = CitySource { requests++; answer() }
}

/** The screen, on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = FakeWeatherApp::class, sdk = [26, 36])
class MainActivityTest {

    private val app: FakeWeatherApp = ApplicationProvider.getApplicationContext()

    private fun MainActivity.shownCities(): List<Pair<String, String>> {
        shadowOf(mainLooper).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.childCount).map(list::getChildAt).filter { it.id != R.id.get_paid_version }.map { row ->
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun MainActivity.noConnection() = findViewById<TextView>(R.id.no_connection)

    @Test
    fun `shows the cities, then no connection, then recovers`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val both = listOf("Oslo" to "-4 °C", "Paris" to "12 °C")
                assertEquals(both, activity.shownCities())
                assertEquals(View.GONE, activity.noConnection().visibility)

                val refresh = activity.findViewById<Button>(R.id.refresh)
                assertEquals("Refresh", refresh.text.toString())
                app.answer = { throw IOException() }
                refresh.performClick()
                assertEquals(both, activity.shownCities())
                assertEquals(View.VISIBLE, activity.noConnection().visibility)
                assertEquals("No connection", activity.noConnection().text.toString())

                app.answer = { listOf(City("Rome", 20.0)) }
                refresh.performClick()
                assertEquals(listOf("Rome" to "20 °C"), activity.shownCities())
                assertEquals(View.GONE, activity.noConnection().visibility)
            }
        }
    }

    @Test
    fun `opened without connection, shows the last cities`() {
        app.cityStore.cities = listOf(City("Paris", 12.4), City("Oslo", null))
        app.answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(listOf("Oslo" to "\u2013", "Paris" to "12 °C"), activity.shownCities())
                assertEquals(View.VISIBLE, activity.noConnection().visibility)
            }
        }
    }

    /** With the real limit of the edition under test: the build runs the tests for each one. */
    @Test
    fun `shows the cities of the edition`() {
        val names = listOf("Berlin", "Oslo", "Paris", "Rome")
        val free = when (BuildConfig.FLAVOR) {
            "free" -> true
            "paid" -> false
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals("com.example.weather.${BuildConfig.FLAVOR}", app.packageName)
        app.answer = { names.map { City(it, 10.0) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val shown = activity.shownCities().map { it.first }
                assertEquals(if (free) names.take(3) else names, shown)

                val list = activity.findViewById<RecyclerView>(R.id.cities)
                val last = list.getChildAt(list.childCount - 1)
                assertEquals(free, last.id == R.id.get_paid_version)
                if (free) {
                    assertEquals(
                        "Get the paid version for all the cities",
                        (last as TextView).text.toString(),
                    )
                }

                app.answer = { names.take(3).map { City(it, 10.0) } }
                activity.findViewById<Button>(R.id.refresh).performClick()
                assertEquals(names.take(3), activity.shownCities().map { it.first })
                assertNull(activity.findViewById<View>(R.id.get_paid_version))
            }
        }
    }

    @Test
    fun `rotation keeps the cities without a new request`() {
        app.answer = { listOf(City("Paris", 12.4)) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { assertEquals(listOf("Paris" to "12 °C"), it.shownCities()) }
            assertEquals(1, app.requests)
        }
    }
}
