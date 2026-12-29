package com.example.weather

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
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

    /** The texts of each row of the list, from top to bottom. */
    private fun rows(): List<List<String>> {
        root.measure(
            MeasureSpec.makeMeasureSpec(1080, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(1920, MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, 1080, 1920)
        return root.findViewById<RecyclerView>(R.id.cities).children.map { row ->
            val texts = if (row is ViewGroup) row.children else sequenceOf(row)
            texts.map { (it as TextView).text.toString() }.toList()
        }.toList()
    }


    @Test
    fun `shows the name and the temperature of each city`() {
        screen.show(WeatherState(listOf(City("Lyon", 15.0), City("Paris", 12.4))))
        assertEquals(listOf(listOf("Lyon", "15 °C"), listOf("Paris", "12 °C")), rows())
    }

    @Test
    fun `no connection is shown only after a failure, above the cities`() {
        val message = root.findViewById<TextView>(R.id.no_connection)
        val cities = listOf(City("Paris", 12.4))
        assertEquals("No connection", message.text.toString())
        assertEquals(View.GONE, message.visibility)

        screen.show(WeatherState(cities, noConnection = true))
        assertEquals(View.VISIBLE, message.visibility)
        assertEquals(listOf(listOf("Paris", "12 °C")), rows())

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

    @Test
    fun `the paid version is proposed below the cities, only when there are more`() {
        val cities = listOf(City("Lyon", 15.0), City("Paris", 12.4))
        val cityRows = listOf(listOf("Lyon", "15 °C"), listOf("Paris", "12 °C"))

        screen.show(WeatherState(cities, hasMoreCities = true))
        assertEquals(cityRows + listOf(listOf("Get the paid version for all the cities")), rows())

        screen.show(WeatherState(cities))
        assertEquals(cityRows, rows())
    }
}
