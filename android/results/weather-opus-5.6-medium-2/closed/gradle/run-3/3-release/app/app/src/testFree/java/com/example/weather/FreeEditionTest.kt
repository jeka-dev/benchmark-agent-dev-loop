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

/** What is built as the free edition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FakeWeatherApplication::class)
class FreeEditionTest {

    private val application = RuntimeEnvironment.getApplication() as FakeWeatherApplication

    @Test
    fun `the application id is the one of the free edition`() {
        assertEquals("com.example.weather.free", application.packageName)
    }

    @Test
    fun `three cities out of four are shown, with the text about the paid version`() {
        application.answer = { listOf("Paris", "Nice", "Lyon", "Amiens").map { City(it, 10.0) } }

        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        assertEquals(3, activity.findViewById<RecyclerView>(R.id.cities).adapter?.itemCount)
        val text = activity.findViewById<TextView>(R.id.getPaidVersion)
        assertEquals("Get the paid version for all the cities", text.text.toString())
        assertEquals(View.VISIBLE, text.visibility)
    }
}
