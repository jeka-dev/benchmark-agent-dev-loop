package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var notes by mutableStateOf(emptyList<Note>())
    private val added = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()

    private fun show(accept: Boolean = true) = compose.setContent {
        NotesScreen(notes, onAdd = { added += it; accept }, onDelete = { deleted += it })
    }

    private fun assertFieldText(expected: String) {
        compose.onNodeWithContentDescription("New note").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(expected)),
        )
    }

    @Test
    fun `Add submits the text then empties the field`() {
        show()
        compose.onNodeWithContentDescription("New note").performTextInput("Buy milk")
        assertFieldText("Buy milk")
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf("Buy milk"), added)
        assertFieldText("")
    }

    @Test
    fun `the field is left alone when the text is refused`() {
        show(accept = false)
        compose.onNodeWithContentDescription("New note").performTextInput("  ")
        compose.onNodeWithText("Add").performClick()
        assertFieldText("  ")
    }

    @Test
    fun `the notes are shown in order, each with its own delete button`() {
        notes = listOf(Note(2, "Call Ann"), Note(1, "Buy milk"))
        show()
        val first = compose.onNodeWithText("Call Ann").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(first.top < second.top)
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        assertEquals(listOf(Note(1, "Buy milk")), deleted)
    }

    @Test
    fun `the content descriptions are on the controls themselves`() {
        notes = listOf(Note(1, "Buy milk"))
        show()
        compose.onNodeWithContentDescription("New note", useUnmergedTree = true)
            .assert(hasSetTextAction())
        compose.onNodeWithContentDescription("Delete Buy milk", useUnmergedTree = true)
            .assertHasClickAction()
    }

    @Test
    fun `a new note is visible even when the list was scrolled down`() {
        notes = (50L downTo 1L).map { Note(it, "Note $it") }
        show()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        notes = listOf(Note(51, "Newest")) + notes
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }
}
