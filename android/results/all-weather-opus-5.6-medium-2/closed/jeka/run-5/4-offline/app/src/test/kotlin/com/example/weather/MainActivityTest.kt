package com.example.weather

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The screen, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private val source = FakeCitySource()
    private val store = FakeCityStore()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        val application = ApplicationProvider.getApplicationContext<WeatherApplication>()
        application.citySource = source
        application.cityStore = store
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() = scenario.close()

    private fun View.texts(): List<String> = when {
        !isVisible -> emptyList()
        this is TextView -> listOf(text.toString())
        this is ViewGroup -> children.flatMap { it.texts() }.toList()
        else -> emptyList()
    }

    private fun assertShown(vararg texts: String) {
        shadowOf(Looper.getMainLooper()).idle()
        // The adapter computes its differences in a background thread.
        val deadline = System.currentTimeMillis() + 5_000
        var shown = shown()
        while (shown != texts.toList() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idle()
            shown = shown()
        }
        assertEquals(texts.toList(), shown)
    }

    private fun shown(): List<String> {
        var texts = emptyList<String>()
        scenario.onActivity { texts = it.findViewById<View>(R.id.root).texts() }
        return texts
    }

    private fun refresh() {
        scenario.onActivity { it.findViewById<View>(R.id.refresh).performClick() }
    }

    @Test
    fun `shows the cities, then no connection, then the new cities`() {
        assertShown("Refresh")

        source.succeed(City("Paris", 12.4), City("Oslo", -3.0))
        assertShown("Oslo", "-3 °C", "Paris", "12 °C", "Refresh")

        refresh()
        source.fail()
        assertShown("No connection", "Oslo", "-3 °C", "Paris", "12 °C", "Refresh")

        refresh()
        source.succeed(City("Paris", 14.5))
        assertShown("Paris", "15 °C", "Refresh")
        assertEquals(3, source.requests.size)
    }

    @Test
    fun `keeps the cities when the screen is rotated`() {
        source.succeed(City("Paris", 12.4))
        assertShown("Paris", "12 °C", "Refresh")
        scenario.recreate()
        assertShown("Paris", "12 °C", "Refresh")
        assertEquals(1, source.requests.size)
    }

    @Test
    fun `only the free edition hides cities after the third one`() {
        val cities = listOf("Rome", "Paris", "Oslo", "Athens").map { City(it, 20.0) }.toTypedArray()
        val firstThree = arrayOf("Athens", "20 °C", "Oslo", "20 °C", "Paris", "20 °C")

        source.succeed(*cities)
        when (BuildConfig.FLAVOR) {
            "free" -> assertShown(*firstThree, "Get the paid version for all the cities", "Refresh")
            else -> assertShown(*firstThree, "Rome", "20 °C", "Refresh")
        }

        refresh()
        source.succeed(*cities.take(3).toTypedArray())
        assertShown("Oslo", "20 °C", "Paris", "20 °C", "Rome", "20 °C", "Refresh")
    }

    @Test
    fun `opened again without connection, shows the last cities and no connection`() {
        source.succeed(City("Paris", null), City("Oslo", -3.0))
        assertShown("Oslo", "-3 °C", "Paris", "–", "Refresh")

        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        source.fail()
        assertShown("No connection", "Oslo", "-3 °C", "Paris", "–", "Refresh")
        assertEquals(2, source.requests.size)
    }
}
