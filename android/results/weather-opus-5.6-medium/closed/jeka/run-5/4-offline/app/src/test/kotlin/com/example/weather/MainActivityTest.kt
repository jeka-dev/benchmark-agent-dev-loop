package com.example.weather

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private val original = MainActivity.citySource
    private var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -2.6)) }

    @Before
    fun setUp() {
        MainActivity.citySource = { CitySource { answer() } }
    }

    @After
    fun tearDown() {
        MainActivity.citySource = original
    }

    /** The store reads and writes on another thread: waits for the screen to show the expected cities. */
    private fun MainActivity.assertShows(cities: List<Pair<String, String>>, noConnection: Boolean) {
        val error = findViewById<TextView>(R.id.error)
        val expected = cities to (if (noConnection) View.VISIBLE else View.GONE)
        val deadline = System.nanoTime() + 10_000_000_000
        while (rows() to error.visibility != expected && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected, rows() to error.visibility)
    }

    private fun MainActivity.rows(): List<Pair<String, String>> {
        shadowOf(Looper.getMainLooper()).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        list.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
        )
        list.layout(0, 0, 1000, 2000)
        return (0 until list.childCount).map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    @Test
    fun `shows the cities, then No connection until a request succeeds`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val error = activity.findViewById<TextView>(R.id.error)
                val refresh = activity.findViewById<TextView>(R.id.refresh)
                val cities = listOf("Oslo" to "-3 °C", "Paris" to "12 °C")

                assertEquals("Refresh", refresh.text.toString())
                activity.assertShows(cities, noConnection = false)

                answer = { throw IOException() }
                refresh.performClick()
                activity.assertShows(cities, noConnection = true)
                assertEquals("No connection", error.text.toString())

                answer = { listOf(City("Rome", 20.5)) }
                refresh.performClick()
                activity.assertShows(listOf("Rome" to "21 °C"), noConnection = false)
            }
        }
    }

    @Test
    fun `shows the cities of the edition being built`() {
        val names = listOf("Athens", "Oslo", "Paris", "Rome")
        answer = { names.map { City(it, 10.0) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val offer = activity.findViewById<TextView>(R.id.more_in_paid)
                assertEquals("Get the paid version for all the cities", offer.text.toString())
                when (BuildConfig.FLAVOR) {
                    "free" -> {
                        assertEquals("com.example.weather.free", activity.packageName)
                        activity.assertShows(names.take(3).map { it to "10 °C" }, noConnection = false)
                        assertEquals(View.VISIBLE, offer.visibility)
                    }
                    "paid" -> {
                        assertEquals("com.example.weather.paid", activity.packageName)
                        activity.assertShows(names.map { it to "10 °C" }, noConnection = false)
                        assertEquals(View.GONE, offer.visibility)
                    }
                    else -> throw AssertionError("Unknown edition ${BuildConfig.FLAVOR}")
                }
            }
        }
    }

    @Test
    fun `opened without connection, shows the cities of the former run`() {
        val file = File(ApplicationProvider.getApplicationContext<Context>().filesDir, "cities.json")
        runBlocking { FileCityStore(file).save(listOf(City("Paris", null), City("Oslo", -2.6))) }
        answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.assertShows(listOf("Oslo" to "-3 °C", "Paris" to "–"), noConnection = true) }
        }
    }
}
