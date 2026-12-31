package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class TestWeatherApp : WeatherApp() {
    override val api = FakeWeatherApi()
    override val store by lazy { FileCityStore(File(filesDir, "cities.json"), Dispatchers.Unconfined) }
}

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = TestWeatherApp::class)
class MainActivityTest {

    private val api get() = ApplicationProvider.getApplicationContext<TestWeatherApp>().api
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
        (0 until list.childCount).map { list.getChildAt(it) }.map {
            it.findViewById<TextView>(R.id.name).text.toString() to
                it.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    /** The list computes its changes in a background thread: leaves it some time. */
    private fun assertRows(vararg expected: Pair<String, String>) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (rows() != expected.toList() && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected.toList(), rows())
    }

    private fun errorVisible() = onScreen {
        val error = it.findViewById<TextView>(R.id.error)
        assertEquals("No connection", error.text.toString())
        error.visibility == View.VISIBLE
    }

    private fun paidVersionVisible() = onScreen {
        val text = it.findViewById<TextView>(R.id.paid_version)
        assertEquals("Get the paid version for all the cities", text.text.toString())
        text.visibility == View.VISIBLE
    }

    private fun refresh() = onScreen { it.findViewById<Button>(R.id.refresh).performClick() }

    @Test
    fun `shows the name and the temperature of each city`() {
        assertEquals(1, api.requests.size)
        api.succeed(City("Paris", 12.4), City("Oslo", -2.6))

        assertRows("Oslo" to "-3 °C", "Paris" to "12 °C")
        assertEquals(false, errorVisible())
    }

    /** The tests run for each edition. */
    @Test
    fun `more than three cities, in this edition`() {
        val cities = listOf("Bern", "Oslo", "Paris", "Rome")
        api.succeed(*cities.map { City(it, 1.0) }.toTypedArray())

        val (id, shown, paidVersion) = when (BuildConfig.FLAVOR) {
            "free" -> Triple("com.example.weather.free", cities.take(3), true)
            "paid" -> Triple("com.example.weather.paid", cities, false)
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(id, BuildConfig.APPLICATION_ID)
        assertRows(*shown.map { it to "1 °C" }.toTypedArray())
        assertEquals(paidVersion, paidVersionVisible())
    }

    @Test
    fun `three cities are all shown, in any edition`() {
        api.succeed(City("Bern", 1.0), City("Oslo", 1.0), City("Paris", 1.0))

        assertRows("Bern" to "1 °C", "Oslo" to "1 °C", "Paris" to "1 °C")
        assertEquals(false, paidVersionVisible())
    }

    @Test
    fun `button shows Refresh, as written`() {
        val shown = onScreen {
            val button = it.findViewById<Button>(R.id.refresh)
            (button.transformationMethod?.getTransformation(button.text, button) ?: button.text).toString()
        }
        assertEquals("Refresh", shown)
    }

    @Test
    fun `failed refresh shows No connection above the cities, until a success`() {
        api.succeed(City("Paris", 12.4))
        assertRows("Paris" to "12 °C")

        refresh()
        assertEquals(2, api.requests.size)
        api.fail()
        assertEquals(true, errorVisible())
        assertRows("Paris" to "12 °C")

        refresh()
        api.succeed(City("Paris", 15.0))
        assertEquals(false, errorVisible())
        assertRows("Paris" to "15 °C")
    }

    @Test
    fun `rotation keeps the cities without a new request`() {
        api.succeed(City("Paris", 12.4))
        assertRows("Paris" to "12 °C")

        scenario.recreate()

        assertRows("Paris" to "12 °C")
        assertEquals(1, api.requests.size)
    }

    @Test
    fun `opened again without connection, shows the last cities received`() {
        api.succeed(City("Paris", 12.4), City("Oslo", null))
        assertRows("Oslo" to "–", "Paris" to "12 °C")

        scenario.close()
        launch()
        assertEquals(2, api.requests.size)
        api.fail()

        assertEquals(true, errorVisible())
        assertRows("Oslo" to "–", "Paris" to "12 °C")
    }
}
