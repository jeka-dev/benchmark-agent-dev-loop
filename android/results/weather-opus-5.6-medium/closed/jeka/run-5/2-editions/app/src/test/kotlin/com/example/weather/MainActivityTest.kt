package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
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
                assertEquals(cities, activity.rows())
                assertEquals(View.GONE, error.visibility)

                answer = { throw IOException() }
                refresh.performClick()
                assertEquals(cities, activity.rows())
                assertEquals("No connection", error.text.toString())
                assertEquals(View.VISIBLE, error.visibility)

                answer = { listOf(City("Rome", 20.5)) }
                refresh.performClick()
                assertEquals(listOf("Rome" to "21 °C"), activity.rows())
                assertEquals(View.GONE, error.visibility)
            }
        }
    }

    @Test
    fun `shows the cities of the edition being built`() {
        val names = listOf("Athens", "Oslo", "Paris", "Rome")
        answer = { names.map { City(it, 10.0) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val shown = activity.rows().map { it.first }
                val offer = activity.findViewById<TextView>(R.id.more_in_paid)
                assertEquals("Get the paid version for all the cities", offer.text.toString())
                when (BuildConfig.FLAVOR) {
                    "free" -> {
                        assertEquals("com.example.weather.free", activity.packageName)
                        assertEquals(names.take(3), shown)
                        assertEquals(View.VISIBLE, offer.visibility)
                    }
                    "paid" -> {
                        assertEquals("com.example.weather.paid", activity.packageName)
                        assertEquals(names, shown)
                        assertEquals(View.GONE, offer.visibility)
                    }
                    else -> throw AssertionError("Unknown edition ${BuildConfig.FLAVOR}")
                }
            }
        }
    }
}
