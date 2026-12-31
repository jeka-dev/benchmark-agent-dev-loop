package com.example.weather

import android.view.View
import android.widget.Button
import android.widget.TextView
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

class FakeWeatherApp : WeatherApp() {
    var requests = 0
    var answer: () -> List<City> = { emptyList() }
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
        return (0 until list.childCount).map {
            val row = list.getChildAt(it)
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
    fun `rotation keeps the cities without a new request`() {
        app.answer = { listOf(City("Paris", 12.4)) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { assertEquals(listOf("Paris" to "12 °C"), it.shownCities()) }
            assertEquals(1, app.requests)
        }
    }
}
