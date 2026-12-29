package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class TestApplication : WeatherApplication() {
    override val citySource = FakeCitySource()
}

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class)
class MainActivityTest {

    private val source get() = (RuntimeEnvironment.getApplication() as TestApplication).citySource
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() = scenario.close()

    private fun <T> onScreen(block: (MainActivity) -> T): T {
        shadowOf(Looper.getMainLooper()).idle()
        var result: Result<T>? = null
        scenario.onActivity { result = runCatching { block(it) } }
        return result!!.getOrThrow()
    }

    private fun rows() = onScreen { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun noConnectionShown() = onScreen { activity ->
        val view = activity.findViewById<TextView>(R.id.no_connection)
        assertEquals("No connection", view.text.toString())
        view.visibility == View.VISIBLE
    }

    private fun clickRefresh() = onScreen { activity ->
        val button = activity.findViewById<Button>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
    }

    @Test
    fun `cities are listed with their temperatures`() {
        source.requests.single().complete(listOf(City("Paris", 12.4), City("Oslo", -3.6)))
        assertEquals(listOf("Oslo" to "-4 °C", "Paris" to "12 °C"), rows())
        assertEquals(false, noConnectionShown())
    }

    @Test
    fun `failed refresh shows the message and keeps the cities until the next success`() {
        source.requests[0].complete(listOf(City("Paris", 12.4)))

        clickRefresh()
        source.requests[1].completeExceptionally(IOException())
        assertEquals(true, noConnectionShown())
        assertEquals(listOf("Paris" to "12 °C"), rows())

        clickRefresh()
        source.requests[2].complete(listOf(City("Paris", 14.0)))
        assertEquals(false, noConnectionShown())
        assertEquals(listOf("Paris" to "14 °C"), rows())
    }

    @Test
    fun `rotation keeps the cities without a new request`() {
        source.requests[0].complete(listOf(City("Paris", 12.4)))
        scenario.recreate()
        assertEquals(listOf("Paris" to "12 °C"), rows())
        assertEquals(1, source.requests.size)
    }
}
