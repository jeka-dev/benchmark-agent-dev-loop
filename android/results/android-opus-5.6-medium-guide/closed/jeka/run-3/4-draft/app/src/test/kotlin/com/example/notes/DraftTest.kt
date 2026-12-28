package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.android.controller.ActivityController

/** The text being typed is not lost before it is added. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private var controller: ActivityController<MainActivity> =
        Robolectric.buildActivity(MainActivity::class.java)

    @After
    fun close() {
        controller.close()
        ApplicationProvider.getApplicationContext<NotesApplication>().database.close()
    }

    private fun field() = rule.onNodeWithContentDescription("New note")

    private fun fieldContent() = field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    @Test
    fun `keeps the text being typed when Android stops the process then restores it`() {
        controller.setup()
        field().performTextInput("Draft")
        rule.waitForIdle()

        val state = Bundle()
        controller.pause().stop().saveInstanceState(state).destroy()
        // Only what can be written to a parcel outlives the process
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(state.throughParcel())

        assertEquals("Draft", fieldContent())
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
