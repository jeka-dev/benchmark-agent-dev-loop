package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The text being typed must be in the saved instance state, the only thing left when Android
 * stops the process then restores the application. MainActivityTest covers the rotation.
 */
@RunWith(AndroidJUnit4::class)
class DraftRestorationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun keepsTheDraftWhenOnlyTheSavedStateIsLeft() {
        var state: NotesState? = NotesState(emptyList(), SortOrder.NEWEST)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NotesScreen(
                state,
                onAdd = { true },
                onSwitchSortOrder = {},
                onTogglePin = {},
                onDelete = {},
            )
        }
        compose.onNodeWithContentDescription("New note").performTextInput("Draft")

        // As in a new process, the notes are not loaded yet when the screen is restored.
        state = null
        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithContentDescription("New note").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Draft")),
        )
    }
}
