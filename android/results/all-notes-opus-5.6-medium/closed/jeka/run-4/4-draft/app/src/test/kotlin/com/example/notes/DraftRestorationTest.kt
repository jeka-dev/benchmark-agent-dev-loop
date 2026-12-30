package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController

/** The text being typed is kept when Android stops the process: for the rotation, see [NotesAppTest]. */
@RunWith(AndroidJUnit4::class)
class DraftRestorationTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private var controller: ActivityController<MainActivity> = Robolectric.buildActivity(MainActivity::class.java)

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
        ApplicationProvider.getApplicationContext<NotesApplication>().database.close()
    }

    @Test
    fun `is kept when the process is stopped in background, then restored`() {
        controller.setup()
        type("Buy mi")

        // Only the saved state remains: neither the activity nor its view model
        val saved = Bundle()
        controller.pause().stop().saveInstanceState(saved).destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved.throughParcel())

        assertDraft("Buy mi")
    }

    private fun type(text: String) = field().performTextInput(text).also { assertDraft(text) }

    private fun assertDraft(text: String) {
        field().assertTextEquals(text)
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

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
