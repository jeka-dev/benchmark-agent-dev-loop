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

    private fun MainActivity.errorVisibility() = findViewById<TextView>(R.id.error).visibility

    @Test
    fun `shows the cities, and no connection only while requests fail`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val refresh = activity.findViewById<Button>(R.id.refresh)
                val expected = listOf("Oslo" to "-4 °C", "Paris" to "12 °C")
                assertEquals(expected, activity.rows())
                assertEquals(View.GONE, activity.errorVisibility())
                assertEquals("Refresh", refresh.layout.text.toString())

                app.answer = { throw IOException() }
                refresh.performClick()
                assertEquals(expected, activity.rows())
                assertEquals(View.VISIBLE, activity.errorVisibility())
                assertEquals("No connection", activity.findViewById<TextView>(R.id.error).text.toString())

                app.answer = { listOf(City("Rome", 21.0)) }
                refresh.performClick()
                assertEquals(listOf("Rome" to "21 °C"), activity.rows())
                assertEquals(View.GONE, activity.errorVisibility())
            }
        }
    }

    /** The tests run for each edition: this one checks the edition being built. */
    @Test
    fun `shows the cities of the edition, and the text about the paid version below them`() {
        val names = listOf("Berlin", "Oslo", "Paris", "Rome", "Zurich")
        app.answer = { names.map { City(it, 10.0) } }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val shown = activity.rows().map { it.first }
                val list = activity.findViewById<RecyclerView>(R.id.cities)
                val last = list.getChildAt(list.childCount - 1)
                val paidVersion = list.findViewById<TextView>(R.id.paid_version)

                when (BuildConfig.FLAVOR) {
                    "free" -> {
                        assertEquals("com.example.weather.free", activity.packageName)
                        assertEquals(names.take(3), shown)
                        assertEquals("Get the paid version for all the cities", paidVersion.text.toString())
                        assertEquals(last, paidVersion)

                        app.answer = { names.take(3).map { City(it, 10.0) } }
                        activity.findViewById<Button>(R.id.refresh).performClick()
                        assertEquals(names.take(3), activity.rows().map { it.first })
                        assertEquals(3, list.adapter?.itemCount)
                    }
                    "paid" -> {
                        assertEquals("com.example.weather.paid", activity.packageName)
                        assertEquals(names, shown)
                        assertEquals(null, paidVersion)
                    }
                    else -> throw AssertionError("Unknown edition ${BuildConfig.FLAVOR}")
                }
            }
        }
    }
}
