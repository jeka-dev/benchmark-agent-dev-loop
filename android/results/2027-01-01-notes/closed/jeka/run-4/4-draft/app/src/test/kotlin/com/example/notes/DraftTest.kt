package com.example.notes

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment

/** The text being typed is kept until it is added. */
@RunWith(AndroidJUnit4::class)
class DraftTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val field get() = compose.onNodeWithContentDescription("New note")

    @Test
    fun `keeps the text being typed when the phone is rotated`() {
        Robolectric.buildActivity(MainActivity::class.java).use { activity ->
            activity.setup()
            field.performTextInput(" Buy mi")
            RuntimeEnvironment.setQualifiers("+land")
            activity.recreate()
            field.assert(hasDraft(" Buy mi"))
        }
    }

    @Test
    fun `keeps the text being typed when the process is stopped, then restored`() {
        val saved = Bundle()
        Robolectric.buildActivity(MainActivity::class.java).use { activity ->
            activity.setup()
            field.performTextInput(" Buy mi")
            compose.waitForIdle()
            activity.pause().stop().saveInstanceState(saved)
        }
        // Only the saved state is given to the new activity: the view model is lost, as with the process
        Robolectric.buildActivity(MainActivity::class.java).use { activity ->
            activity.setup(throughParcel(saved))
            field.assert(hasDraft(" Buy mi"))
        }
    }

    /** Android keeps the state out of the process, as bytes. */
    private fun throughParcel(bundle: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(bundle)
            parcel.setDataPosition(0)
            return parcel.readBundle(MainActivity::class.java.classLoader)!!
        } finally {
            parcel.recycle()
        }
    }

    private fun hasDraft(text: String) = SemanticsMatcher("contains exactly '$text'") {
        it.config.getOrNull(SemanticsProperties.EditableText)?.text == text
    }
}
