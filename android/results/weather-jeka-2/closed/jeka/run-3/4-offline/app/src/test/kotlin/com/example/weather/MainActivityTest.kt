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

open class TestApplication : WeatherApplication() {
    override val citySource = FakeCitySource()
    override val cityStore = FakeCityStore()
    override val maxCities: Int = 3
}

class UnlimitedTestApplication : TestApplication() {
    override val maxCities = Int.MAX_VALUE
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
        (0 until list.childCount).map(list::getChildAt).filter { it.id != R.id.get_paid_version }.map { row ->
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

    /** The text of the last line of the list, if it is not a city. */
    private fun textBelowCities() = onScreen { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (list.getChildAt(list.childCount - 1) as? TextView)?.text?.toString()
    }

    private val fourCities = listOf("Rome", "Paris", "Oslo", "Berlin").map { City(it, 10.0) }

    @Test
    fun `limited edition shows three cities, and the text below when there are more`() {
        source.requests[0].complete(fourCities)
        assertEquals(listOf("Berlin", "Oslo", "Paris"), rows().map { it.first })
        assertEquals("Get the paid version for all the cities", textBelowCities())

        clickRefresh()
        source.requests[1].complete(fourCities.take(3))
        assertEquals(listOf("Oslo", "Paris", "Rome"), rows().map { it.first })
        assertEquals(null, textBelowCities())
    }

    @Test
    @Config(application = UnlimitedTestApplication::class)
    fun `unlimited edition shows all the cities, without the text`() {
        source.requests[0].complete(fourCities)
        assertEquals(listOf("Berlin", "Oslo", "Paris", "Rome"), rows().map { it.first })
        assertEquals(null, textBelowCities())
    }

    @Test
    fun `city whose station is down has a dash, also when reopened without connection`() {
        source.requests[0].complete(listOf(City("Paris", null), City("Oslo", 3.0)))
        assertEquals(listOf("Oslo" to "3 °C", "Paris" to "–"), rows())

        scenario.close()
        launch()
        source.requests[1].completeExceptionally(IOException())
        assertEquals(listOf("Oslo" to "3 °C", "Paris" to "–"), rows())
        assertEquals(true, noConnectionShown())
    }
}
