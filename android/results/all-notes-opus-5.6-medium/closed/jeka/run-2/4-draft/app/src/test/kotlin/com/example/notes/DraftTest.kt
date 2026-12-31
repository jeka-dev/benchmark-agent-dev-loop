package com.example.notes

import android.os.Bundle
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** The text being typed is kept when Android recreates the screen. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun `is kept when the phone is rotated`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { activity ->
            field().performTextInput("Buy mi")
            compose.waitForIdle()
            activity.recreate()
            field().assertTextEquals("Buy mi")
        }
    }

    /** Only the saved state remains: the new activity gets a new view model. */
    @Test
    fun `is kept when the process is stopped then restored`() {
        val savedState = Bundle()
        Robolectric.buildActivity(MainActivity::class.java).setup().use { activity ->
            field().performTextInput("Buy mi")
            compose.waitForIdle()
            activity.pause().stop().saveInstanceState(savedState)
        }
        Robolectric.buildActivity(MainActivity::class.java).setup(savedState).use {
            field().assertTextEquals("Buy mi")
        }
    }

    private fun field() = compose.onNodeWithContentDescription("New note")
}
