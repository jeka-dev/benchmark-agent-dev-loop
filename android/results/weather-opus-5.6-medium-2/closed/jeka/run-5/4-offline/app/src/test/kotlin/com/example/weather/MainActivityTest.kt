package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }
    override val cityStore = MemoryCityStore()
    override val citySource = CitySource { answer() }
}

/** The screen, with its real layouts, on the JVM. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val application get() = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun <T> ActivityScenario<MainActivity>.read(block: (MainActivity) -> T): T {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2)) // the animations of the list
        var result: T? = null
        onActivity { result = block(it) }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun ActivityScenario<MainActivity>.rows() = read { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map(list::getChildAt).filter { it.id != R.id.paid_version }.map { row ->
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun ActivityScenario<MainActivity>.message() = read { activity ->
        activity.findViewById<TextView>(R.id.no_connection)
            .takeIf { it.visibility == View.VISIBLE }?.text?.toString()
    }

    /** The text below the cities, checked to be the last line. */
    private fun ActivityScenario<MainActivity>.paidVersion() = read { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        list.findViewById<TextView>(R.id.paid_version)?.also {
            assertEquals(list.childCount - 1, list.indexOfChild(it))
        }?.text?.toString()
    }

    private fun ActivityScenario<MainActivity>.refresh() =
        read { it.findViewById<View>(R.id.refresh).performClick() }

    @Test
    fun `shows the cities and the button`() {
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(listOf("Oslo" to "-4 °C", "Paris" to "12 °C"), screen.rows())
            assertEquals(null, screen.message())
            val button = screen.read { it.findViewById<TextView>(R.id.refresh) }
            val shown = button.transformationMethod?.getTransformation(button.text, button) ?: button.text
            assertEquals("Refresh", shown.toString())
        }
    }

    @Test
    fun `opened again without connection, it shows the last cities and the message`() {
        application.answer = { listOf(City("Paris", 12.4), City("Oslo", null)) }
        ActivityScenario.launch(MainActivity::class.java).use { it.rows() }
        application.answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(listOf("Oslo" to "–", "Paris" to "12 °C"), screen.rows())
            assertEquals("No connection", screen.message())
        }
    }

    /** Runs for each edition, with its real configuration. */
    @Test
    fun `the edition shows the cities it should`() {
        val names = listOf("Athens", "Oslo", "Paris", "Rome")
        val (expectedId, expectedNames, expectedText) = when (BuildConfig.FLAVOR) {
            "free" -> Triple("com.example.weather.free", names.take(3), "Get the paid version for all the cities")
            "paid" -> Triple("com.example.weather.paid", names, null)
            else -> error("Unknown edition: ${BuildConfig.FLAVOR}")
        }
        assertEquals(expectedId, BuildConfig.APPLICATION_ID)
        application.answer = { names.reversed().map { City(it, 10.0) } }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(expectedNames, screen.rows().map { it.first })
            assertEquals(expectedText, screen.paidVersion())

            application.answer = { names.take(3).map { City(it, 10.0) } }
            screen.refresh()
            assertEquals(names.take(3), screen.rows().map { it.first })
            assertEquals(null, screen.paidVersion())
        }
    }

    @Test
    fun `a failure shows the message and keeps the cities, until a success`() {
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            application.answer = { throw IOException() }
            screen.refresh()
            assertEquals("No connection", screen.message())
            assertEquals(listOf("Oslo" to "-4 °C", "Paris" to "12 °C"), screen.rows())

            screen.read { it.recreate() } // as when the device rotates
            assertEquals("No connection", screen.message())
            assertEquals(listOf("Oslo" to "-4 °C", "Paris" to "12 °C"), screen.rows())

            application.answer = { listOf(City("Rome", 20.5)) }
            screen.refresh()
            assertEquals(null, screen.message())
            assertEquals(listOf("Rome" to "21 °C"), screen.rows())
        }
    }
}
