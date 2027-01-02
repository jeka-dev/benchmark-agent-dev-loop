package com.example.weather

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

class TestApplication : WeatherApplication() {
    var requestCount = 0
    var answer: () -> List<City> = { emptyList() }
    override val citySource = CitySource { requestCount++; answer() }
    override val cityStore = MemoryCityStore()
}

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private val cities = listOf(City("Paris", 12.4, "rain"), City("Oslo", -3.6, "snow"))

    private fun <T> ActivityScenario<MainActivity>.read(block: (MainActivity) -> T): T {
        ShadowLooper.idleMainLooper()
        var result: Result<T>? = null
        onActivity { result = runCatching { block(it) } }
        return result!!.getOrThrow()
    }

    private fun ActivityScenario<MainActivity>.rows() = read { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map { i ->
            val row = list.getChildAt(i)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun ActivityScenario<MainActivity>.noConnectionShown() =
        read { it.findViewById<View>(R.id.no_connection).isShown }

    private fun ActivityScenario<MainActivity>.clickRefresh() =
        read { it.findViewById<View>(R.id.refresh).performClick() }

    private val expectedRows = listOf("Oslo" to "-4 °C", "Paris" to "12 °C")

    @Test
    fun showsTheCitiesAtStart() {
        app.answer = { cities }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(expectedRows, screen.rows())
            assertEquals(false, screen.noConnectionShown())
        }
    }

    @Test
    fun textsAreTheOnesOfTheContract() {
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            fun shownText(id: Int) = screen.read {
                val view = it.findViewById<TextView>(id)
                val text = view.text
                (view.transformationMethod?.getTransformation(text, view) ?: text).toString()
            }
            assertEquals("Refresh", shownText(R.id.refresh))
            assertEquals("No connection", shownText(R.id.no_connection))
        }
    }

    @Test
    fun failureShowsNoConnectionAndKeepsTheCitiesUntilASuccess() {
        app.answer = { cities }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            app.answer = { throw IOException() }
            screen.clickRefresh()
            assertEquals(true, screen.noConnectionShown())
            assertEquals(expectedRows, screen.rows())

            app.answer = { listOf(City("Rome", 20.0, "sun")) }
            screen.clickRefresh()
            assertEquals(false, screen.noConnectionShown())
            assertEquals(listOf("Rome" to "20 °C"), screen.rows())
        }
    }

    @Test
    fun rotationKeepsTheCitiesWithoutANewRequest() {
        app.answer = { cities }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.recreate()
            assertEquals(expectedRows, screen.rows())
            assertEquals(1, app.requestCount)
        }
    }

    @Test
    fun unknownTemperatureIsAnEnDash() {
        app.answer = { listOf(City("Oslo", null, "snow")) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(listOf("Oslo" to "\u2013"), screen.rows())
        }
    }

    @Test
    fun openedWithoutConnectionShowsTheLastCities() {
        app.answer = { cities }
        ActivityScenario.launch(MainActivity::class.java).close()

        app.answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(expectedRows, screen.rows())
            assertEquals(true, screen.noConnectionShown())
        }
    }
}
