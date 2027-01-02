package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val DRAFT = "  Buy milk\nand bread "

private val hasDraft = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(DRAFT))

/** The text being typed is kept when the activity is created again, as by a rotation. */
@RunWith(AndroidJUnit4::class)
class NewNoteRotationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `keeps the text being typed`() {
        compose.onNodeWithContentDescription("New note").performTextInput(DRAFT)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("New note").assert(hasDraft)
    }
}

/** The text being typed is kept when only the saved state remains, as when Android stops the process. */
@RunWith(AndroidJUnit4::class)
class NewNoteRestorationTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `keeps the text being typed`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NotesScreen(
                state = NotesState(emptyList(), NoteOrder.NEWEST),
                onAdd = { true },
                onSwitchOrder = {},
                onTogglePin = {},
                onDelete = {},
            )
        }
        compose.onNodeWithContentDescription("New note").performTextInput(DRAFT)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("New note").assert(hasDraft)
    }
}
