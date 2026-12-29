package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The screen itself, on the JVM. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private var requests = 0
    private var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -3.0)) }

    @Before
    fun setRepository() {
        ApplicationProvider.getApplicationContext<WeatherApplication>().repository = CityRepository {
            requests++
            answer()
        }
    }

    private fun MainActivity.rows(): List<Pair<String, String>> {
        // The adapter computes the differences in a background thread
        val list = findViewById<RecyclerView>(R.id.cities)
        val adapter = list.adapter as CityAdapter
        return (0 until adapter.itemCount).map {
            val holder = adapter.onCreateViewHolder(list, 0)
            adapter.onBindViewHolder(holder, it)
            holder.name.text.toString() to holder.temperature.text.toString()
        }
    }

    private fun MainActivity.waitForRows(expected: List<Pair<String, String>>) {
        val end = System.currentTimeMillis() + 5_000
        while (rows() != expected && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(expected, rows())
    }

    private fun MainActivity.assertError(visibility: Int) {
        val error = findViewById<TextView>(R.id.error)
        assertEquals("No connection", error.text.toString())
        assertEquals(visibility, error.visibility)
    }

    private fun MainActivity.waitForError() {
        val end = System.currentTimeMillis() + 5_000
        while (findViewById<View>(R.id.error).visibility != View.VISIBLE && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertError(View.VISIBLE)
    }

    @Test
    fun `shows, keeps and refreshes the cities`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val refresh = activity.findViewById<Button>(R.id.refresh)
                val both = listOf("Oslo" to "-3 °C", "Paris" to "12 °C")
                assertEquals("Refresh", refresh.text.toString())
                activity.waitForRows(both)
                activity.assertError(View.GONE)

                answer = { throw IOException() }
                refresh.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                activity.waitForRows(both)
                activity.assertError(View.VISIBLE)

                answer = { listOf(City("Rome", 20.5)) }
                refresh.performClick()
                activity.waitForRows(listOf("Rome" to "21 °C"))
                activity.assertError(View.GONE)
                assertEquals(3, requests)
            }
        }
    }

    /** Runs for each edition: the expectations depend on the one being built. */
    @Test
    fun `the free edition shows three cities and the text, the paid one shows them all`() {
        val names = listOf("Lima", "Oslo", "Paris", "Quito", "Rome")
        answer = { names.map { City(it, 1.0) } }
        val (shown, visibility) = when (BuildConfig.FLAVOR) {
            "free" -> names.take(3) to View.VISIBLE
            "paid" -> names to View.GONE
            else -> error("Unknown edition: ${BuildConfig.FLAVOR}")
        }
        val applicationId = ApplicationProvider.getApplicationContext<WeatherApplication>().packageName
        assertEquals("com.example.weather.${BuildConfig.FLAVOR}", applicationId)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.waitForRows(shown.map { it to "1 °C" })
                val getPaid = activity.findViewById<TextView>(R.id.get_paid)
                assertEquals("Get the paid version for all the cities", getPaid.text.toString())
                assertEquals(visibility, getPaid.visibility)

                answer = { names.take(3).map { City(it, 2.0) } }
                activity.findViewById<Button>(R.id.refresh).performClick()
                activity.waitForRows(names.take(3).map { it to "2 °C" })
                assertEquals(View.GONE, getPaid.visibility)
            }
        }
    }

    @Test
    fun `opened again without connection, shows the last cities, even without temperature`() {
        val expected = listOf("Oslo" to "\u2013", "Paris" to "12 °C")
        answer = { listOf(City("Paris", 12.4), City("Oslo", null)) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.waitForRows(expected) }
        }

        answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.waitForRows(expected)
                it.waitForError()
            }
        }
    }

    @Test
    fun `a rotation keeps the cities without a new request`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { it.waitForRows(listOf("Oslo" to "-3 °C", "Paris" to "12 °C")) }
            assertEquals(1, requests)
        }
    }
}
