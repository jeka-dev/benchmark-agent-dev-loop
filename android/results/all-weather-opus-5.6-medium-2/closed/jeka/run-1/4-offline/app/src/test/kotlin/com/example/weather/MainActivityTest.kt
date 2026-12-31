package com.example.weather

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper.idleMainLooper

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    var requestCount = 0
    override val cityStore = MemoryCityStore()
    override val citySource = CitySource {
        requestCount++
        answer()
    }
}

/** The screen, with Robolectric: on the JVM, without any device. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [26, 36])
class MainActivityTest {

    private val application = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun ActivityScenario<MainActivity>.texts(): List<String> {
        idleMainLooper()
        val texts = mutableListOf<String>()
        onActivity { activity ->
            fun visit(view: View) {
                if (view.visibility != View.VISIBLE) return
                if (view is TextView) {
                    // What is displayed, once transformed: a button could show its text in capitals.
                    texts += (view.transformationMethod?.getTransformation(view.text, view) ?: view.text).toString()
                }
                if (view is ViewGroup) for (i in 0 until view.childCount) visit(view.getChildAt(i))
            }
            visit(activity.findViewById(R.id.root))
        }
        return texts
    }

    private fun ActivityScenario<MainActivity>.refresh() {
        onActivity { it.findViewById<View>(R.id.refresh).performClick() }
    }

    @Test
    fun `shows the cities, refreshes them, and tells when there is no connection`() {
        application.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(listOf("Oslo", "-4 °C", "Paris", "12 °C", "Refresh"), screen.texts())

            application.answer = { throw IOException("test") }
            screen.refresh()
            assertEquals(
                listOf("No connection", "Oslo", "-4 °C", "Paris", "12 °C", "Refresh"),
                screen.texts(),
            )

            application.answer = { listOf(City("Paris", 15.0)) }
            screen.refresh()
            assertEquals(listOf("Paris", "15 °C", "Refresh"), screen.texts())
        }
    }

    @Test
    fun `keeps the cities when the screen rotates`() {
        application.answer = { listOf(City("Paris", 12.4)) }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.recreate()
            assertEquals(listOf("Paris", "12 °C", "Refresh"), screen.texts())
            assertEquals(1, application.requestCount)
        }
    }

    /** The tests run once per edition. */
    @Test
    fun `each edition has its application id and shows its cities`() {
        application.answer = { listOf("Rome", "Paris", "Oslo", "Berlin").map { City(it, 1.0) } }
        val firstThree = listOf("Berlin", "1 °C", "Oslo", "1 °C", "Paris", "1 °C")
        val (id, texts) = when (BuildConfig.FLAVOR) {
            "free" -> "com.example.weather.free" to firstThree + "Get the paid version for all the cities"
            "paid" -> "com.example.weather.paid" to firstThree + listOf("Rome", "1 °C")
            else -> error("Unknown edition: ${BuildConfig.FLAVOR}")
        }
        assertEquals(id, BuildConfig.APPLICATION_ID)
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(texts + "Refresh", screen.texts())

            // Three cities: nothing is left out, whatever the edition.
            application.answer = { listOf("Rome", "Paris", "Oslo").map { City(it, 1.0) } }
            screen.refresh()
            assertEquals(listOf("Oslo", "1 °C", "Paris", "1 °C", "Rome", "1 °C", "Refresh"), screen.texts())
        }
    }

    @Test
    fun `without connection, shows the last cities received when it opens`() {
        application.cityStore.cities = listOf(City("Paris", null), City("Oslo", 3.1))
        application.answer = { throw IOException("test") }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            assertEquals(listOf("No connection", "Oslo", "3 °C", "Paris", "–", "Refresh"), screen.texts())
        }
    }
}
