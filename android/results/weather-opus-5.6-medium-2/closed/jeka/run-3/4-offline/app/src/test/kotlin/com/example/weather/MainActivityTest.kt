package com.example.weather

import android.os.Looper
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

/** The real screen, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = MainActivityTest.TestApplication::class)
class MainActivityTest {

    class TestApplication : WeatherApplication() {
        var answer: () -> List<City> = { emptyList() }
        override val citySource = CitySource { answer() }
    }

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun MainActivity.rows(): List<Pair<String, String>> {
        shadowOf(Looper.getMainLooper()).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        list.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
        )
        list.layout(0, 0, 1000, 2000)
        return (0 until list.childCount).filter { list.getChildAt(it).id != R.id.paid_version }.map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    /** Waits for the list to show this: it computes its changes on a background thread. */
    private fun MainActivity.assertShows(expected: List<Pair<String, String>>, paidVersion: Boolean = false) {
        val list = findViewById<RecyclerView>(R.id.cities)
        fun shown() = rows() to (list.findViewById<View>(R.id.paid_version) != null)

        val deadline = System.nanoTime() + 10_000_000_000
        while (shown() != expected to paidVersion && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected to paidVersion, shown())
    }

    private fun MainActivity.assertError(visibility: Int) {
        val error = findViewById<TextView>(R.id.error)
        val deadline = System.nanoTime() + 10_000_000_000
        while (error.visibility != visibility && System.nanoTime() < deadline) {
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(visibility, error.visibility)
    }

    @Test
    fun `shows the cities, and no connection only while requests fail`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val refresh = activity.findViewById<Button>(R.id.refresh)
                val expected = listOf("Oslo" to "-4 °C", "Paris" to "12 °C")
                activity.assertShows(expected)
                activity.assertError(View.GONE)
                assertEquals("Refresh", refresh.layout.text.toString())

                app.answer = { throw IOException() }
                refresh.performClick()
                activity.assertShows(expected)
                activity.assertError(View.VISIBLE)
                assertEquals("No connection", activity.findViewById<TextView>(R.id.error).text.toString())

                app.answer = { listOf(City("Rome", 21.0)) }
                refresh.performClick()
                activity.assertShows(listOf("Rome" to "21 °C"))
                activity.assertError(View.GONE)
            }
        }
    }

    /** The tests run for each edition: this one checks the edition being built. */
    @Test
    fun `shows the cities of the edition, and the text about the paid version below them`() {
        val names = listOf("Berlin", "Oslo", "Paris", "Rome", "Zurich")
        val rows = names.map { it to "10 °C" }
        app.answer = { names.map { City(it, 10.0) } }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.cities)

                when (BuildConfig.FLAVOR) {
                    "free" -> {
                        assertEquals("com.example.weather.free", activity.packageName)
                        activity.assertShows(rows.take(3), paidVersion = true)
                        val paidVersion = list.findViewById<TextView>(R.id.paid_version)
                        assertEquals("Get the paid version for all the cities", paidVersion.text.toString())
                        assertEquals(list.getChildAt(list.childCount - 1), paidVersion)

                        app.answer = { names.take(3).map { City(it, 10.0) } }
                        activity.findViewById<Button>(R.id.refresh).performClick()
                        activity.assertShows(rows.take(3), paidVersion = false)
                    }
                    "paid" -> {
                        assertEquals("com.example.weather.paid", activity.packageName)
                        activity.assertShows(rows, paidVersion = false)
                    }
                    else -> throw AssertionError("Unknown edition ${BuildConfig.FLAVOR}")
                }
            }
        }
    }

    @Test
    fun `opened again without connection, shows the last cities received`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", null)) }
        val expected = listOf("Oslo" to "–", "Paris" to "12 °C")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.assertShows(expected) }
        }

        app.answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.assertShows(expected)
                it.assertError(View.VISIBLE)
            }
        }
    }
}
