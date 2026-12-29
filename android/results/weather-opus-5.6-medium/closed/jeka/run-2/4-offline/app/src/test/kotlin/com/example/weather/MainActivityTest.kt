package com.example.weather

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

open class PaidTestApplication : WeatherApplication() {
    override val citySource = FakeCitySource()
    override val cityStore = FakeCityStore()
    override val edition = Edition.PAID
}

class FreeTestApplication : PaidTestApplication() {
    override val edition = Edition.FREE
}

/** The screen itself, on the JVM, thanks to Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = PaidTestApplication::class, sdk = [26, 36])
class MainActivityTest {

    private val paidVersion = listOf("Get the paid version for all the cities")
    private val fourCities = arrayOf(City("Rome", 21.5), City("Paris", 12.4), City("Oslo", -3.6), City("Berlin", 8.0))

    private val app get() = ApplicationProvider.getApplicationContext<PaidTestApplication>()
    private val source get() = app.citySource

    @Test
    fun `shows the cities, then keeps them when a refresh fails`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4), City("Oslo", -3.6))
            scenario.assertRows(listOf("Oslo", "-4 °C"), listOf("Paris", "12 °C"))
            assertEquals(View.GONE, scenario.noConnection().visibility)

            scenario.clickRefresh()
            source.fail()
            scenario.assertRows(listOf("Oslo", "-4 °C"), listOf("Paris", "12 °C"))
            assertEquals(View.VISIBLE, scenario.noConnection().visibility)
            assertEquals("No connection", scenario.noConnection().text)

            scenario.clickRefresh()
            source.succeed(City("Rome", 21.5))
            scenario.assertRows(listOf("Rome", "22 °C"))
            assertEquals(View.GONE, scenario.noConnection().visibility)
        }
    }

    @Test
    fun `a rotation keeps the cities without requesting them again`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4))
            scenario.recreate()
            scenario.assertRows(listOf("Paris", "12 °C"))
            assertEquals(1, source.requests.size)
        }
    }

    @Test
    @Config(application = FreeTestApplication::class)
    fun `the free edition offers the paid one below three cities, only when there are more`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(*fourCities)
            scenario.assertRows(
                listOf("Berlin", "8 °C"), listOf("Oslo", "-4 °C"), listOf("Paris", "12 °C"), paidVersion
            )

            scenario.clickRefresh()
            source.succeed(City("Paris", 12.4))
            scenario.assertRows(listOf("Paris", "12 °C"))
        }
    }

    @Test
    fun `the paid edition shows all the cities, and nothing below`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(*fourCities)
            scenario.assertRows(
                listOf("Berlin", "8 °C"), listOf("Oslo", "-4 °C"), listOf("Paris", "12 °C"), listOf("Rome", "22 °C")
            )
        }
    }

    @Test
    fun `an unknown temperature is shown as a dash`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4), City("Oslo", null))
            scenario.assertRows(listOf("Oslo", "–"), listOf("Paris", "12 °C"))
        }
    }

    @Test
    fun `opened without connection, shows the last cities received`() {
        app.cityStore.saved = listOf(City("Paris", 12.4), City("Oslo", null))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.fail()
            scenario.assertRows(listOf("Oslo", "–"), listOf("Paris", "12 °C"))
            assertEquals(View.VISIBLE, scenario.noConnection().visibility)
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
    private fun ActivityScenario<MainActivity>.assertRows(vararg expected: List<String>) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (rows() != expected.toList() && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected.toList(), rows())
    }

    /** The texts of each row of the list, from top to bottom. */
    private fun ActivityScenario<MainActivity>.rows(): List<List<String>> {
        shadowOf(Looper.getMainLooper()).idle()
        lateinit var rows: List<List<String>>
        onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.cities)
            val adapter = list.adapter!!
            rows = (0 until adapter.itemCount).map { position ->
                val holder = adapter.createViewHolder(list, adapter.getItemViewType(position))
                adapter.bindViewHolder(holder, position)
                texts(holder.itemView)
            }
        }
        return rows
    }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> view.children.flatMap(::texts).toList()
        else -> emptyList()
    }
}
