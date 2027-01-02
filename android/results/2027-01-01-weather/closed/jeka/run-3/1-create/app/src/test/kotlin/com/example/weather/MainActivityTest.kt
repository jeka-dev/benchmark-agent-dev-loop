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

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    var requests = 0
    override val citiesSource = CitiesSource { requests++; answer() }
}

@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun ActivityScenario<MainActivity>.assertShows(vararg cities: String, noConnection: Boolean = false) {
        shadowOf(Looper.getMainLooper()).idle()
        onActivity { activity ->
            val rows = activity.findViewById<RecyclerView>(R.id.cities).children.map { row ->
                "${row.findViewById<TextView>(R.id.name).text}|${row.findViewById<TextView>(R.id.temperature).text}"
            }
            assertEquals(cities.toList(), rows.toList())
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
}
