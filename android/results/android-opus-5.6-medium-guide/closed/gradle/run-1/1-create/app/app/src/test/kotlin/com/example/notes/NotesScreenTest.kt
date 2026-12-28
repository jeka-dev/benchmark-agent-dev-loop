package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The screen, without the storage. */
@RunWith(RobolectricTestRunner::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var notes by mutableStateOf(emptyList<Note>())
    private val added = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()
    private var accept = true

    private fun show(vararg shown: Note) {
        notes = shown.toList()
        compose.setContent {
            NotesScreen(notes, onAdd = { added += it; accept }, onDelete = { deleted += it })
        }
    }

    @Test
    fun `Add sends the text and empties the field`() {
        show()
        compose.onNodeWithContentDescription("New note").performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()

        assertEquals(listOf("Buy milk"), added)
        compose.onNodeWithText("Buy milk").assertDoesNotExist()
    }

    @Test
    fun `Add leaves the field as it is when the text is refused`() {
        accept = false
        show()
        compose.onNodeWithContentDescription("New note").performTextInput("   ")
        compose.onNodeWithText("Add").performClick()

        compose.onNodeWithContentDescription("New note").assertTextContains("   ")
    }

    @Test
    fun `shows the notes in order, each with its delete button`() {
        val milk = Note(2, "Buy milk")
        show(milk, Note(1, "100% sure"))

        val top = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot().top
        assertTrue(top < compose.onNodeWithText("100% sure").getUnclippedBoundsInRoot().top)
        compose.onNodeWithContentDescription("Delete 100% sure").assertIsDisplayed()

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        assertEquals(listOf(milk), deleted)
    }

    @Test
    fun `scrolls back to the top when a note is added`() {
        show(*(50L downTo 1L).map { Note(it, "Note $it") }.toTypedArray())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        compose.onNodeWithText("Note 50").assertDoesNotExist()

        notes = listOf(Note(51, "Note 51")) + notes

        compose.onNodeWithText("Note 51").assertIsDisplayed()
    }
}
