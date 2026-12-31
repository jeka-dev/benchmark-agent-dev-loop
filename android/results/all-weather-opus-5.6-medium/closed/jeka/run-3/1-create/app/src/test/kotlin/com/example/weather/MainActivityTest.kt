package com.example.weather

import android.view.View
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

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    override val citiesSource = CitiesSource { answer() }
}

/** The real screen, with its layouts, on the JVM. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val app: TestApplication = ApplicationProvider.getApplicationContext()

    private fun MainActivity.rows(): List<Pair<String, String>> {
        shadowOf(mainLooper).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.childCount).map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun MainActivity.noConnection() = findViewById<TextView>(R.id.no_connection)

    private fun MainActivity.clickRefresh() {
        val button = findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
        shadowOf(mainLooper).idle()
    }

    @Test
    fun `shows the cities, and no connection while the requests fail`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }
        val expected = listOf("Oslo" to "-4 °C", "Paris" to "12 °C")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                assertEquals(expected, it.rows())
                assertEquals(View.GONE, it.noConnection().visibility)

                app.answer = { throw IOException() }
                it.clickRefresh()
                assertEquals(expected, it.rows())
                assertEquals(View.VISIBLE, it.noConnection().visibility)
                assertEquals("No connection", it.noConnection().text.toString())
            }
            scenario.recreate() // As a rotation does
            scenario.onActivity {
                assertEquals(expected, it.rows())
                assertEquals(View.VISIBLE, it.noConnection().visibility)

                app.answer = { listOf(City("Rome", 21.5)) }
                it.clickRefresh()
                assertEquals(listOf("Rome" to "22 °C"), it.rows())
                assertEquals(View.GONE, it.noConnection().visibility)
            }
        }
    }
}
