package com.example.notes

import android.content.res.Configuration
import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment

/** The text being typed must not be lost before Add is pressed. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() {
        ApplicationProvider.getApplicationContext<NotesApplication>().database.close()
    }

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun assertFieldText(text: String) {
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    @Test
    fun `the text being typed is kept when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            field.performTextInput("Buy mi")

            // A rotation creates the activity again, in the other orientation
            RuntimeEnvironment.setQualifiers("+land")
            scenario.recreate()

            scenario.onActivity {
                assertEquals(Configuration.ORIENTATION_LANDSCAPE, it.resources.configuration.orientation)
            }
            assertFieldText("Buy mi")
        }
    }

    @Test
    fun `the text being typed is kept when the process is stopped then restored`() {
        val first = Robolectric.buildActivity(MainActivity::class.java).setup()
        field.performTextInput("Buy mi")

        // Only the saved state outlives the process, as bytes: neither the activity nor its view model do
        val state = Bundle()
        first.pause().stop().saveInstanceState(state).destroy()
        val restored = Robolectric.buildActivity(MainActivity::class.java).setup(state.throughParcel())

        assertFieldText("Buy mi")
        restored.pause().stop().destroy()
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
