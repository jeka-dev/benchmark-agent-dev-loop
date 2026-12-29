package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** The text being typed is kept when Android destroys the activity, then restores it. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun field() = compose.onNodeWithContentDescription("New note")

    @Test
    fun `keeps the text being typed when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            field().performTextInput(" my draft ")
            scenario.recreate() // As a rotation does
            field().assertTextContains(" my draft ")
        }
    }

    /** Only the saved state remains, as bytes: the new activity has a new view model. */
    @Test
    fun `keeps the text being typed when the process is stopped, then restored`() {
        val saved = Bundle()
        Robolectric.buildActivity(MainActivity::class.java).setup().use { activity ->
            field().performTextInput(" my draft ")
            compose.waitForIdle()
            activity.pause().stop().saveInstanceState(saved)
        }
        Robolectric.buildActivity(MainActivity::class.java).setup(saved.throughBytes()).use {
            field().assertTextContains(" my draft ")
        }
    }

    private fun Bundle.throughBytes(): Bundle {
        val parcel = Parcel.obtain()
        parcel.writeBundle(this)
        val bytes = parcel.marshall()
        parcel.recycle()
        val copy = Parcel.obtain()
        copy.unmarshall(bytes, 0, bytes.size)
        copy.setDataPosition(0)
        return copy.readBundle(MainActivity::class.java.classLoader)!!.also { copy.recycle() }
    }
}
