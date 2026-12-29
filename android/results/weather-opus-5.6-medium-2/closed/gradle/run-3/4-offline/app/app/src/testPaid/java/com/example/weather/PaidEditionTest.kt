package com.example.weather

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What is built as the paid edition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FakeWeatherApplication::class)
class PaidEditionTest {

    private val application = RuntimeEnvironment.getApplication() as FakeWeatherApplication

    @Test
    fun `the application id is the one of the paid edition`() {
        assertEquals("com.example.weather.paid", application.packageName)
    }

    @Test
    fun `the four cities are shown, without the text about the paid version`() {
        application.answer = { listOf("Paris", "Nice", "Lyon", "Amiens").map { City(it, 10.0) } }

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        assertEquals(4, activity.findViewById<RecyclerView>(R.id.cities).adapter?.itemCount)
        val text = activity.findViewById<TextView>(R.id.getPaidVersion)
        assertEquals("Get the paid version for all the cities", text.text.toString())
        assertEquals(View.GONE, text.visibility)
    }
}
