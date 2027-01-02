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
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The real screen, on the JVM, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private var requests = 0
    private val store = MemoryCityStore()
    private var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -3.0)) }

    private fun onScreen(check: (ActivityScenario<MainActivity>) -> Unit) {
        val app = ApplicationProvider.getApplicationContext<WeatherApp>()
        app.api = WeatherApi { requests++; answer() }
        app.store = store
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

    /** Runs for each edition, with what this edition must show. */
    @Test
    fun `beyond three cities, the free edition shows three and the hint, the paid one shows all`() {
        answer = { listOf("Rome", "Paris", "Oslo", "Berlin").map { City(it, 1.0) } }
        onScreen { scenario ->
            scenario.onActivity {
                val names = it.rows().map { row -> row.first }
                val hint = it.findViewById<TextView>(R.id.get_paid_version)
                assertEquals("Get the paid version for all the cities", hint.text.toString())
                when (BuildConfig.FLAVOR) {
                    "free" -> {
                        assertEquals("com.example.weather.free", it.packageName)
                        assertEquals(listOf("Berlin", "Oslo", "Paris"), names)
                        assertEquals(View.VISIBLE, hint.visibility)
                    }
                    "paid" -> {
                        assertEquals("com.example.weather.paid", it.packageName)
                        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome"), names)
                        assertEquals(View.GONE, hint.visibility)
                    }
                    else -> fail("Unknown edition ${BuildConfig.FLAVOR}")
                }
            }
        }
    }

    @Test
    fun `three cities are all shown, without hint, in both editions`() {
        answer = { listOf("Paris", "Oslo", "Berlin").map { City(it, 1.0) } }
        onScreen { scenario ->
            scenario.onActivity {
                assertEquals(3, it.rows().size)
                assertEquals(View.GONE, it.findViewById<View>(R.id.get_paid_version).visibility)
            }
        }
    }

    @Test
    fun `opened without connection, shows the saved cities and No connection`() {
        store.cities = listOf(City("Paris", 12.4), City("Oslo", null))
        answer = { throw IOException() }
        onScreen { scenario ->
            scenario.onActivity {
                assertEquals(listOf("Oslo" to "–", "Paris" to "12 °C"), it.rows())
                assertEquals(View.VISIBLE, it.errorVisibility())
            }
        }
    }
}
