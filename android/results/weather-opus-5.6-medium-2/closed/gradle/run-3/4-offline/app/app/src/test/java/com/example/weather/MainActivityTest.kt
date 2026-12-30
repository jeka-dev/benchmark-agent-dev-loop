package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class FakeWeatherApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    override val citySource = CitySource { answer() }
    override val cityStore = FakeCityStore()
}

/** The screen itself, run on the JVM by Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FakeWeatherApplication::class)
class MainActivityTest {

    private val application = RuntimeEnvironment.getApplication() as FakeWeatherApplication

    private fun start() = Robolectric.buildActivity(MainActivity::class.java).setup().get().also { idle() }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun MainActivity.refresh() {
        findViewById<View>(R.id.refresh).performClick()
        idle()
    }

    private fun MainActivity.rows() = findViewById<RecyclerView>(R.id.cities).children.map {
        it.findViewById<TextView>(R.id.name).text.toString() to
            it.findViewById<TextView>(R.id.temperature).text.toString()
    }.toList()

    private fun MainActivity.noConnection() = findViewById<TextView>(R.id.noConnection)

    @Test
    fun `cities are shown at start, in alphabetical order`() {
        application.answer = { listOf(City("Paris", 12.4), City("Lyon", 14.5)) }

        val activity = start()

        assertEquals(listOf("Lyon" to "15 °C", "Paris" to "12 °C"), activity.rows())
        assertEquals(View.GONE, activity.noConnection().visibility)
    }

    @Test
    fun `the button shows Refresh, not in capitals`() {
        val button = start().findViewById<Button>(R.id.refresh)

        val shown = button.transformationMethod?.getTransformation(button.text, button) ?: button.text
        assertEquals("Refresh", shown.toString())
    }

    @Test
    fun `No connection is shown over the cities until a request succeeds`() {
        application.answer = { listOf(City("Paris", 12.4)) }
        val activity = start()

        application.answer = { throw IOException() }
        activity.refresh()
        assertEquals("No connection", activity.noConnection().text.toString())
        assertEquals(View.VISIBLE, activity.noConnection().visibility)
        assertEquals(listOf("Paris" to "12 °C"), activity.rows())

        application.answer = { listOf(City("Paris", 20.0)) }
        activity.refresh()
        assertEquals(View.GONE, activity.noConnection().visibility)
        assertEquals(listOf("Paris" to "20 °C"), activity.rows())
    }

    @Test
    fun `a city without temperature is shown with an en dash`() {
        application.answer = { listOf(City("Paris", null), City("Lyon", 14.5)) }

        assertEquals(listOf("Lyon" to "15 °C", "Paris" to "\u2013"), start().rows())
    }

    @Test
    fun `without connection, the last cities received are shown when the application is opened`() {
        application.answer = { listOf(City("Paris", 12.4)) }
        start().finish()

        application.answer = { throw IOException() }
        val activity = start()

        assertEquals(listOf("Paris" to "12 °C"), activity.rows())
        assertEquals(View.VISIBLE, activity.noConnection().visibility)
    }
}
