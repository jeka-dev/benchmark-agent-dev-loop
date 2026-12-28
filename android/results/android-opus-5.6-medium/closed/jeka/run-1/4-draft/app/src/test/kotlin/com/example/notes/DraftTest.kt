package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** The text being typed is kept when Android creates the activity again. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun type(text: String) = compose.onNodeWithContentDescription("New note").performTextInput(text)

    private fun assertDraft(text: String) {
        compose.onNodeWithContentDescription("New note").assert(hasSetTextAction() and hasText(text))
    }

    @Test
    fun `keeps the text being typed when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            type("Buy milk")
            scenario.recreate()
            assertDraft("Buy milk")
        }
    }

    /** Only the saved state is left then: neither the activity nor its view models. */
    @Test
    fun `keeps the text being typed when the process is stopped then restored`() {
        val state = Bundle()
        Robolectric.buildActivity(MainActivity::class.java).setup().use { activity ->
            type("Buy milk")
            compose.waitForIdle()
            activity.pause().stop().saveInstanceState(state)
        }
        Robolectric.buildActivity(MainActivity::class.java).setup(state.throughParcel()).use {
            assertDraft("Buy milk")
        }
    }

    /** Android keeps the state out of the process, serialized. */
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
