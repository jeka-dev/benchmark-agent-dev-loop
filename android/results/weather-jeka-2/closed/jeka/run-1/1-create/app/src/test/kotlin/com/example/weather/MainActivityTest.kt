package com.example.weather

import android.os.Looper
import android.view.View
import android.widget.TextView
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

    private fun rows() = onScreen { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.cities)
        (0 until list.childCount).map {
            val row = list.getChildAt(it)
            row.findViewById<TextView>(R.id.name).text.toString() to
                row.findViewById<TextView>(R.id.temperature).text.toString()
        }
    }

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
}
