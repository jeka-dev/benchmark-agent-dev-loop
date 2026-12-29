package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class FakeApplication : WeatherApplication() {
    var requestCount = 0
    var answer: () -> List<City> = { emptyList() }
    override val citySource = CitySource { requestCount++; answer() }
    override val cityStore = MemoryCityStore()
}

/** The real screen, with its layouts, run on the JVM by Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = FakeApplication::class)
class MainActivityTest {

    private val app = ApplicationProvider.getApplicationContext<FakeApplication>()

    private fun MainActivity.rows(): List<Pair<String, String>> {
        shadowOf(Looper.getMainLooper()).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.childCount).map(list::getChildAt).filter { it.id != R.id.get_paid_version }.map { row ->
            row.findViewById<TextView>(R.id.city_name).text.toString() to
                row.findViewById<TextView>(R.id.city_temperature).text.toString()
        }
    }

    /** Waits for the expected rows: the list computes its changes in a background thread. */
    private fun MainActivity.assertRows(expected: List<Pair<String, String>>) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (rows() != expected && System.nanoTime() < deadline) {
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.MILLISECONDS)
        }
        assertEquals(expected, rows())
    }

    private fun MainActivity.refresh() {
        findViewById<Button>(R.id.refresh).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun MainActivity.assertNoConnection(visible: Boolean) {
        val message = findViewById<TextView>(R.id.no_connection)
        assertEquals("No connection", message.text.toString())
        assertEquals(if (visible) View.VISIBLE else View.GONE, message.visibility)
    }

    private fun onScreen(test: (MainActivity) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity(test) }
    }

    @Test
    fun `shows the cities in order with their temperature`() {
        app.answer = { listOf(City("Paris", 12.4), City("Berlin", 7.6)) }
        onScreen {
            it.assertRows(listOf("Berlin" to "8 °C", "Paris" to "12 °C"))
            it.assertNoConnection(visible = false)
        }
    }

    @Test
    fun `button is displayed as Refresh, not in capitals`() = onScreen {
        val button = it.findViewById<Button>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        assertEquals(null, button.transformationMethod)
    }

    @Test
    fun `failed refresh keeps the cities, then a success hides the message`() {
        app.answer = { listOf(City("Paris", 12.4)) }
        onScreen {
            it.assertRows(listOf("Paris" to "12 °C"))

            app.answer = { throw IOException() }
            it.refresh()
            it.assertNoConnection(visible = true)
            it.assertRows(listOf("Paris" to "12 °C"))

            app.answer = { listOf(City("Paris", 15.0)) }
            it.refresh()
            it.assertNoConnection(visible = false)
            it.assertRows(listOf("Paris" to "15 °C"))
        }
    }

    /** The text of the last row, when it is not a city. */
    private fun MainActivity.textBelowCities(): String? {
        val list = findViewById<RecyclerView>(R.id.cities)
        return (list.getChildAt(list.childCount - 1) as? TextView)?.text?.toString()
    }

    /** Run for each edition by 'jeka android: buildVariants'. */
    @Test
    fun `free edition shows three cities and the offer, paid edition shows them all`() {
        app.answer = { listOf("Rome", "Paris", "Oslo", "Berlin", "Madrid").map { City(it, 10.0) } }
        onScreen {
            val names = it.rows().map { (name, _) -> name }
            when (BuildConfig.FLAVOR) {
                "free" -> {
                    assertEquals("com.example.weather.free", app.packageName)
                    assertEquals(listOf("Berlin", "Madrid", "Oslo"), names)
                    assertEquals("Get the paid version for all the cities", it.textBelowCities())
                }
                "paid" -> {
                    assertEquals("com.example.weather.paid", app.packageName)
                    assertEquals(listOf("Berlin", "Madrid", "Oslo", "Paris", "Rome"), names)
                    assertEquals(null, it.textBelowCities())
                }
                else -> fail("Unknown edition ${BuildConfig.FLAVOR}")
            }
        }
    }

    @Test
    fun `no offer when there are only three cities`() {
        app.answer = { listOf("Rome", "Paris", "Oslo").map { City(it, 10.0) } }
        onScreen {
            assertEquals(3, it.rows().size)
            assertEquals(null, it.textBelowCities())
        }
    }

    @Test
    fun `opened without connection, shows the saved cities and the message`() {
        app.cityStore.saved = listOf(City("Paris", 12.4), City("Berlin", null))
        app.answer = { throw IOException() }
        onScreen {
            it.assertRows(listOf("Berlin" to "–", "Paris" to "12 °C"))
            it.assertNoConnection(visible = true)
        }
    }

    @Test
    fun `rotation keeps the cities without a new request`() {
        app.answer = { listOf(City("Paris", 12.4)) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { it.assertRows(listOf("Paris" to "12 °C")) }
        }
        assertEquals(1, app.requestCount)
    }
}
