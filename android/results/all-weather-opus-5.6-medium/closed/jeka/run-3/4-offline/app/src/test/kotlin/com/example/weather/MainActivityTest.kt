package com.example.weather

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

class TestApplication : WeatherApplication() {
    var answer: () -> List<City> = { emptyList() }
    override val citiesSource = CitiesSource { answer() }
    override val citiesStore by lazy { FileCitiesStore(File(filesDir, "cities.json"), Dispatchers.Unconfined) }
}

/** The real screen, with its layouts, on the JVM. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class MainActivityTest {

    private val app: TestApplication = ApplicationProvider.getApplicationContext()

    private fun MainActivity.rows(): List<Pair<String, String>> {
        shadowOf(mainLooper).idle()
        val list = findViewById<RecyclerView>(R.id.cities)
        return (0 until list.childCount).filter { list.getChildAt(it).id != R.id.get_paid_version }.map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

    private fun MainActivity.noConnection() = findViewById<TextView>(R.id.no_connection)

    private fun MainActivity.clickRefresh() {
        val button = findViewById<TextView>(R.id.refresh)
        assertEquals("Refresh", button.text.toString())
        button.performClick()
        shadowOf(mainLooper).idle()
    }

    @Test
    fun `shows the cities, and no connection while the requests fail`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", -3.6)) }
        val expected = listOf("Oslo" to "-4 °C", "Paris" to "12 °C")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                assertEquals(expected, it.rows())
                assertEquals(View.GONE, it.noConnection().visibility)

                app.answer = { throw IOException() }
                it.clickRefresh()
                assertEquals(expected, it.rows())
                assertEquals(View.VISIBLE, it.noConnection().visibility)
                assertEquals("No connection", it.noConnection().text.toString())
            }
            scenario.recreate() // As a rotation does
            scenario.onActivity {
                assertEquals(expected, it.rows())
                assertEquals(View.VISIBLE, it.noConnection().visibility)

                app.answer = { listOf(City("Rome", 21.5)) }
                it.clickRefresh()
                assertEquals(listOf("Rome" to "22 °C"), it.rows())
                assertEquals(View.GONE, it.noConnection().visibility)
            }
        }
    }

    /** Runs in the build of each edition, with its own expectations. */
    @Test
    fun `each edition shows its cities, and the free one tells about the others`() {
        val names = listOf("Amiens", "Lyon", "Oslo", "Paris", "Rome")
        app.answer = { names.reversed().map { City(it, 10.0) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val shown = activity.rows().map { it.first }
                val list = activity.findViewById<RecyclerView>(R.id.cities)
                val text = list.findViewById<TextView>(R.id.get_paid_version)
                when (BuildConfig.FLAVOR) {
                    "free" -> {
                        assertEquals("com.example.weather.free", activity.packageName)
                        assertEquals(names.take(3), shown)
                        assertEquals("Get the paid version for all the cities", text.text.toString())
                        assertEquals("below the cities", list.getChildAt(list.childCount - 1), text)

                        app.answer = { names.take(3).map { City(it, 10.0) } }
                        activity.clickRefresh()
                        assertEquals(names.take(3), activity.rows().map { it.first })
                        assertEquals(3, list.adapter!!.itemCount)
                    }
                    "paid" -> {
                        assertEquals("com.example.weather.paid", activity.packageName)
                        assertEquals(names, shown)
                        assertNull(text)
                    }
                    else -> fail("Unknown edition ${BuildConfig.FLAVOR}")
                }
            }
        }
    }

    @Test
    fun `opened again without connection, shows the last cities, even with an unknown temperature`() {
        app.answer = { listOf(City("Paris", 12.4), City("Oslo", null)) }
        val expected = listOf("Oslo" to "\u2013", "Paris" to "12 °C")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals(expected, it.rows()) }
        }
        app.answer = { throw IOException() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                assertEquals(expected, it.rows())
                assertEquals(View.VISIBLE, it.noConnection().visibility)
            }
        }
    }
}
