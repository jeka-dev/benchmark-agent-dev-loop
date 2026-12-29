package com.example.weather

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
import android.os.Looper

open class TestWeatherApplication : WeatherApplication() {
    override val citiesSource = FakeCitiesSource()
    override val citiesStore = FakeCitiesStore()
    override val edition: Edition = Edition.FREE
}

class PaidTestWeatherApplication : TestWeatherApplication() {
    override val edition: Edition = Edition.PAID
}

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestWeatherApplication::class)
class MainActivityTest {

    private val source get() = ApplicationProvider.getApplicationContext<TestWeatherApplication>().citiesSource

    @Test
    fun showsTheCitiesAndTheFailures() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4), City("Oslo", -3.0))
            scenario.check(listOf("Oslo" to "-3 °C", "Paris" to "12 °C"), View.GONE)

            scenario.refresh()
            source.fail()
            scenario.check(listOf("Oslo" to "-3 °C", "Paris" to "12 °C"), View.VISIBLE)

            scenario.refresh()
            source.succeed(City("Paris", 15.0))
            scenario.check(listOf("Paris" to "15 °C"), View.GONE)
        }
    }

    @Test
    fun rotationKeepsTheCitiesWithoutANewRequest() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(City("Paris", 12.4))
            scenario.recreate()

            scenario.check(listOf("Paris" to "12 °C"), View.GONE)
            assertEquals(1, source.requests.size)
        }
    }

    @Test
    fun freeEditionOffersThePaidVersionBelowThreeCities() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(*fourCities)
            scenario.check(listOf("Berlin" to "7 °C", "Oslo" to "-3 °C", "Paris" to "12 °C"), View.GONE)
            scenario.checkOffer(View.VISIBLE)

            scenario.refresh()
            source.succeed(City("Paris", 12.4))
            scenario.check(listOf("Paris" to "12 °C"), View.GONE)
            scenario.checkOffer(View.GONE)
        }
    }

    @Test
    @Config(application = PaidTestWeatherApplication::class)
    fun paidEditionShowsAllTheCitiesWithoutOffer() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.succeed(*fourCities)
            scenario.check(
                listOf("Berlin" to "7 °C", "Oslo" to "-3 °C", "Paris" to "12 °C", "Rome" to "22 °C"),
                View.GONE,
            )
            scenario.checkOffer(View.GONE)
        }
    }

    @Test
    fun reopenedWithoutConnectionShowsTheLastCitiesAndTheUnknownTemperatures() {
        ActivityScenario.launch(MainActivity::class.java).use {
            source.succeed(City("Paris", 12.4), City("Oslo", null))
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            source.fail()
            scenario.check(listOf("Oslo" to "–", "Paris" to "12 °C"), View.VISIBLE)
        }
    }

    private val fourCities =
        arrayOf(City("Rome", 21.5), City("Paris", 12.4), City("Oslo", -3.0), City("Berlin", 7.2))

    private fun ActivityScenario<MainActivity>.checkOffer(visibility: Int) = onActivity {
        val offer = it.findViewById<TextView>(R.id.paid_version)
        assertEquals("Get the paid version for all the cities", offer.text.toString())
        assertEquals(visibility, offer.visibility)
    }

    private fun ActivityScenario<MainActivity>.refresh() = onActivity {
        val button = it.findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun ActivityScenario<MainActivity>.check(cities: List<Pair<String, String>>, error: Int) = onActivity {
        // The list compares its former and new content in a background thread.
        val list = it.findViewById<RecyclerView>(R.id.cities)
        val deadline = System.nanoTime() + 5_000_000_000
        while (list.rows() != cities && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(cities, list.rows())

        val message = it.findViewById<TextView>(R.id.error)
        assertEquals("No connection", message.text.toString())
        assertEquals(error, message.visibility)
    }

    private fun RecyclerView.rows() = (0 until childCount).map { i ->
        val row = getChildAt(i)
        row.findViewById<TextView>(R.id.name).text.toString() to
            row.findViewById<TextView>(R.id.temperature).text.toString()
    }
}
