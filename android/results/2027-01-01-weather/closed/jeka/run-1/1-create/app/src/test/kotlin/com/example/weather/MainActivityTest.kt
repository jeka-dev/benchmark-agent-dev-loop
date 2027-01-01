package com.example.weather

import android.view.View
import android.widget.Button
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

/** The real screen, on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private var requests = 0
    private var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -3.0)) }

    private fun onScreen(check: (ActivityScenario<MainActivity>) -> Unit) {
        ApplicationProvider.getApplicationContext<WeatherApp>().api = WeatherApi { requests++; answer() }
        ActivityScenario.launch(MainActivity::class.java).use(check)
    }

    private fun MainActivity.rows(): List<Pair<String, String>> {
        shadowOf(mainLooper).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.childCount).map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun MainActivity.refresh() {
        findViewById<Button>(R.id.refresh).performClick()
        shadowOf(mainLooper).idle()
    }

    private fun MainActivity.errorVisibility() = findViewById<View>(R.id.error).visibility

    @Test
    fun `shows the sorted cities and a refresh button`() = onScreen { scenario ->
        scenario.onActivity {
            assertEquals(listOf("Oslo" to "-3 °C", "Paris" to "12 °C"), it.rows())
            assertEquals(View.GONE, it.errorVisibility())
            assertEquals("Refresh", it.findViewById<Button>(R.id.refresh).text.toString())
        }
    }

    @Test
    fun `a failure shows No connection and keeps the cities, until a success`() = onScreen { scenario ->
        scenario.onActivity {
            val before = it.rows()
            answer = { throw IOException() }
            it.refresh()
            assertEquals(View.VISIBLE, it.errorVisibility())
            assertEquals("No connection", it.findViewById<TextView>(R.id.error).text.toString())
            assertEquals(before, it.rows())

            answer = { listOf(City("Rome", 20.6)) }
            it.refresh()
            assertEquals(View.GONE, it.errorVisibility())
            assertEquals(listOf("Rome" to "21 °C"), it.rows())
        }
    }

    @Test
    fun `a rotation keeps the cities without a new request`() = onScreen { scenario ->
        scenario.recreate()
        scenario.onActivity { assertEquals(2, it.rows().size) }
        assertEquals(1, requests)
    }
}
