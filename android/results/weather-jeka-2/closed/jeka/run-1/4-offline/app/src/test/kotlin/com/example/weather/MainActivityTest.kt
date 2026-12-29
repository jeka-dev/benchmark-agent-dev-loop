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
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class TestApplication : WeatherApplication() {
    override val citySource = FakeCitySource()
    override val cityStore = FakeCityStore()
}

@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class)
class MainActivityTest {

    private val requests get() = ApplicationProvider.getApplicationContext<TestApplication>().citySource.requests
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() = scenario.close()

    private fun <T> onScreen(read: (MainActivity) -> T): T {
        // The differences between two lists are computed on another thread
        repeat(10) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        var result: Result<T>? = null
        scenario.onActivity { result = runCatching { read(it) } }
        return result!!.getOrThrow()
    }

    private fun texts() = onScreen { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map { list.getChildAt(it) }.flatMap {
            when (it) {
                is ViewGroup -> it.children.toList()
                else -> listOf(it)
            }
        }.map { (it as TextView).text.toString() }
    }

    private fun rows() = texts().chunked(2) { (name, temperature) -> name to temperature }

    private fun error() = onScreen {
        it.findViewById<TextView>(R.id.error).run { if (visibility == View.VISIBLE) text.toString() else null }
    }

    private fun tapRefresh() = onScreen {
        val button = it.findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
    }

    @Test
    fun `shows the cities, then keeps them when a refresh fails`() {
        requests[0].complete(listOf(PARIS, OSLO))
        assertEquals(listOf("Oslo" to "-4 °C", "Paris" to "12 °C"), rows())
        assertEquals(null, error())

        tapRefresh()
        requests[1].completeExceptionally(IOException())
        assertEquals("No connection", error())
        assertEquals(listOf("Oslo" to "-4 °C", "Paris" to "12 °C"), rows())

        tapRefresh()
        requests[2].complete(listOf(PARIS))
        assertEquals(null, error())
        assertEquals(listOf("Paris" to "12 °C"), rows())
    }

    @Test
    fun `a rotation keeps the cities without requesting them again`() {
        requests[0].complete(listOf(PARIS))
        scenario.recreate()
        assertEquals(listOf("Paris" to "12 °C"), rows())
        assertEquals(1, requests.size)
    }

    /** Runs once per edition: each one is built with its own BuildConfig. */
    @Test
    fun `the free edition shows three cities and proposes the paid one, which shows them all`() {
        val four = listOf("Berlin", "Lyon", "Oslo", "Paris")
        requests[0].complete(four.reversed().map { City(it, 1.0, "sun") })
        val expected = when (BuildConfig.FLAVOR) {
            "free" -> four.take(3).flatMap { listOf(it, "1 °C") } + "Get the paid version for all the cities"
            "paid" -> four.flatMap { listOf(it, "1 °C") }
            else -> error("Unknown edition ${BuildConfig.FLAVOR}")
        }
        assertEquals(expected, texts())

        // Nothing to propose once they all fit
        tapRefresh()
        requests[1].complete(four.take(3).map { City(it, 1.0, "sun") })
        assertEquals(four.take(3).flatMap { listOf(it, "1 °C") }, texts())
    }

    @Test
    fun `each edition has its application id`() =
        assertEquals("com.example.weather.${BuildConfig.FLAVOR}", BuildConfig.APPLICATION_ID)

    @Test
    fun `without connection, a new start shows the last cities, with an en dash for an unknown temperature`() {
        requests[0].complete(listOf(PARIS, City("Lyon", null, "sun")))
        rows()
        scenario.close()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        requests[1].completeExceptionally(IOException())
        assertEquals(listOf("Lyon" to "\u2013", "Paris" to "12 °C"), rows())
        assertEquals("No connection", error())
    }
}
