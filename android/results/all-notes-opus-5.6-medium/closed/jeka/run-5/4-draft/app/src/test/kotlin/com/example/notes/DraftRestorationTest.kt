package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController

/** The text being typed is kept when Android destroys the screen, then creates it again. */
@RunWith(AndroidJUnit4::class)
class DraftRestorationTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var controller: ActivityController<MainActivity>

    /** Not earlier: the rule must run first. */
    @Before
    fun setUp() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    }

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    @Test
    fun `keeps the text when the activity is recreated, as by a rotation`() {
        field().performTextInput("  Draft ")
        controller.recreate()
        field().assertTextContains("  Draft ")
    }

    @Test
    fun `keeps the text when the process is stopped then restored`() {
        field().performTextInput("  Draft ")
        compose.waitForIdle()
        val saved = Bundle()
        controller.pause().stop().saveInstanceState(saved).destroy()

        // Only what goes through a parcel survives the process: a new activity, with a new view model.
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved.throughParcel())
        field().assertTextContains("  Draft ")
    }

    private fun Bundle.throughParcel(): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(this)
            parcel.setDataPosition(0)
            return parcel.readBundle(MainActivity::class.java.classLoader)!!
        } finally {
            parcel.recycle()
        }
    }
}
