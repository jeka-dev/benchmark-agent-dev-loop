package com.example.notes

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The text being typed is saved with the state of the screen, on rotation or process death. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DraftRestorationTest {

    @get:Rule
    val compose = createComposeRule()

    private val restoration = StateRestorationTester(compose)

    @Before
    fun setUp() {
        restoration.setContent {
            NotesScreen(
                notes = emptyList(),
                sortOrder = SortOrder.NEWEST,
                onSwitchSortOrder = {},
                onAdd = { true },
                onSetPinned = { _, _ -> },
                onDelete = {},
            )
        }
    }

    @Test
    fun `the text being typed is kept when the screen is restored`() {
        field().performTextInput("Buy milk")
        restoration.emulateSavedInstanceStateRestore()
        field().assert(hasInput("Buy milk"))
    }

    @Test
    fun `the text of an added note does not come back when the screen is restored`() {
        field().performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()
        restoration.emulateSavedInstanceStateRestore()
        field().assert(hasInput(""))
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun hasInput(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
