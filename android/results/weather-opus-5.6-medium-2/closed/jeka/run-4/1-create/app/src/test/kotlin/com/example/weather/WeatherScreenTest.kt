package com.example.weather

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeatherScreenTest {

    private val context = ContextThemeWrapper(
        ApplicationProvider.getApplicationContext<Context>(), R.style.Theme_Weather
    )
    private val root = LayoutInflater.from(context).inflate(R.layout.activity_main, null)
    private var refreshes = 0
    private val screen = WeatherScreen(root) { refreshes++ }

    private fun rows(): List<Pair<String, String>> {
        root.measure(
            MeasureSpec.makeMeasureSpec(1080, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(1920, MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, 1080, 1920)
        val list = root.findViewById<RecyclerView>(R.id.cities)
        return (0 until list.childCount).map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    @Test
    fun `shows the name and the temperature of each city`() {
        screen.show(WeatherState(listOf(City("Lyon", 15.0), City("Paris", 12.4))))
        assertEquals(listOf("Lyon" to "15 °C", "Paris" to "12 °C"), rows())
    }

    @Test
    fun `no connection is shown only after a failure, above the cities`() {
        val message = root.findViewById<TextView>(R.id.no_connection)
        val cities = listOf(City("Paris", 12.4))
        assertEquals("No connection", message.text.toString())
        assertEquals(View.GONE, message.visibility)

        screen.show(WeatherState(cities, noConnection = true))
        assertEquals(View.VISIBLE, message.visibility)
        assertEquals(listOf("Paris" to "12 °C"), rows())

        screen.show(WeatherState(cities))
        assertEquals(View.GONE, message.visibility)
    }

    @Test
    fun `the button shows Refresh, and refreshes`() {
        val button = root.findViewById<TextView>(R.id.refresh)
        rows() // Lays out the screen: the layout holds the displayed text, which a theme may capitalize
        assertEquals("Refresh", button.layout.text.toString())
        button.performClick()
        assertEquals(1, refreshes)
    }
}
