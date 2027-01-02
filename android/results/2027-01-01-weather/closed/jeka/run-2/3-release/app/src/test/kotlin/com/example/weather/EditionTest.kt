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
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** What the edition being built shows. 'jeka android: buildVariants' runs it for both. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApplication::class, sdk = [36])
class EditionTest {

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()

    private fun <T> byEdition(free: T, paid: T): T = when (BuildConfig.FLAVOR) {
        "free" -> free
        "paid" -> paid
        else -> error("Unknown edition ${BuildConfig.FLAVOR}")
    }

    /** Checks the number of rows, and whether the text about the paid version is shown. */
    private fun assertShown(cityCount: Int, rows: Int, paidVersionText: Boolean) {
        app.answer = { List(cityCount) { City("City $it", 10.0) } }
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            ShadowLooper.idleMainLooper()
            var shown: Pair<Int, Boolean>? = null
            screen.onActivity {
                shown = it.findViewById<RecyclerView>(R.id.cities).adapter!!.itemCount to
                    it.findViewById<View>(R.id.get_paid_version).isShown
            }
            assertEquals(rows to paidVersionText, shown)
        }
    }

    @Test
    fun applicationId() {
        val expected = byEdition("com.example.weather.free", "com.example.weather.paid")
        assertEquals(expected, BuildConfig.APPLICATION_ID)
        assertEquals(expected, app.packageName)
    }

    @Test
    fun threeCitiesAreAllShown() = assertShown(3, rows = 3, paidVersionText = false)

    @Test
    fun moreThanThreeCities() {
        assertShown(4, rows = byEdition(3, 4), paidVersionText = byEdition(true, false))
        assertShown(50, rows = byEdition(3, 50), paidVersionText = byEdition(true, false))
    }

    @Test
    fun paidVersionText() {
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            var text: String? = null
            screen.onActivity { text = it.findViewById<TextView>(R.id.get_paid_version).text.toString() }
            assertEquals("Get the paid version for all the cities", text)
        }
    }
}
