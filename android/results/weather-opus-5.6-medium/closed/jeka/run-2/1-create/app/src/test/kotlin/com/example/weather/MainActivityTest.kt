package com.example.weather

import android.os.Looper
import android.view.View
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

class TestWeatherApplication : WeatherApplication() {
    override val citySource = FakeCitySource()
}

/** The screen itself, on the JVM, thanks to Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestWeatherApplication::class, sdk = [26, 36])
class MainActivityTest {

    private val source get() = ApplicationProvider.getApplicationContext<TestWeatherApplication>().citySource

    @Test
    fun `shows the cities, then keeps them when a refresh fails`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4), City("Oslo", -3.6))
            scenario.assertRows("Oslo" to "-4 °C", "Paris" to "12 °C")
            assertEquals(View.GONE, scenario.noConnection().visibility)

            scenario.clickRefresh()
            source.fail()
            scenario.assertRows("Oslo" to "-4 °C", "Paris" to "12 °C")
            assertEquals(View.VISIBLE, scenario.noConnection().visibility)
            assertEquals("No connection", scenario.noConnection().text)

            scenario.clickRefresh()
            source.succeed(City("Rome", 21.5))
            scenario.assertRows("Rome" to "22 °C")
            assertEquals(View.GONE, scenario.noConnection().visibility)
        }
    }

    @Test
    fun `a rotation keeps the cities without requesting them again`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4))
            scenario.recreate()
            scenario.assertRows("Paris" to "12 °C")
            assertEquals(1, source.requests.size)
        }
    }

    private fun ActivityScenario<MainActivity>.clickRefresh() = onActivity {
        val button = it.findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text)
        button.performClick()
    }

    private fun ActivityScenario<MainActivity>.noConnection(): TextView {
        lateinit var view: TextView
        shadowOf(Looper.getMainLooper()).idle()
        onActivity { view = it.findViewById(R.id.noConnection) }
        return view
    }

    /** The adapter compares the lists in a background thread: waits for the expected rows, 5 seconds at most. */
    private fun ActivityScenario<MainActivity>.assertRows(vararg expected: Pair<String, String>) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (rows() != expected.toList() && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected.toList(), rows())
    }

    private fun ActivityScenario<MainActivity>.rows(): List<Pair<String, String>> {
        shadowOf(Looper.getMainLooper()).idle()
        lateinit var rows: List<Pair<String, String>>
        onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.cities)
            val adapter = list.adapter as CityAdapter
            rows = adapter.currentList.indices.map { position ->
                val holder = adapter.createViewHolder(list, 0)
                adapter.bindViewHolder(holder, position)
                holder.binding.name.text.toString() to holder.binding.temperature.text.toString()
            }
        }
        return rows
    }
}
