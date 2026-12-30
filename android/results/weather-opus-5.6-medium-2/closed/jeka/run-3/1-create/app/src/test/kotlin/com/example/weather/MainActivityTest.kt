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
        return (0 until list.childCount).map {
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
}
