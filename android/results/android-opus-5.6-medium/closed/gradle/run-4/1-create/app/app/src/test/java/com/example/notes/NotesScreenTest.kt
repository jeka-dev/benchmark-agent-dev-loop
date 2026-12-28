package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.example.notes.data.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotesScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var notes by mutableStateOf(emptyList<Note>())

    @Before
    fun setUp() = compose.setContent {
        NotesScreen(
            notes = notes,
            onAdd = { text ->
                if (text.isNotBlank()) notes = listOf(Note(notes.size + 1L, text)) + notes
                text.isNotBlank()
            },
            onDelete = { notes = notes - it },
        )
    }

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun `adding shows the note and empties the field`() {
        add("Buy milk")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `adding a blank text leaves the field as it is`() {
        add("  ")
        assertEquals("  ", fieldText())
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `the newest note is above the others`() {
        add("First")
        add("Second")
        val first = compose.onNodeWithText("First").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Second").getUnclippedBoundsInRoot()
        assertTrue(second.bottom <= first.top)
    }

    @Test
    fun `the delete button deletes its note`() {
        add("Buy milk")
        add("100% sure")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.onAllNodesWithText("Buy milk").assertCountEquals(0)
        compose.onNodeWithText("100% sure").assertIsDisplayed()
    }

    @Test
    fun `a note added while the list is scrolled down is shown`() {
        notes = (50L downTo 1L).map { Note(it, "Note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(49)
        add("Latest")
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }
}
