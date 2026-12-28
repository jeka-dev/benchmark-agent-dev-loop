package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The labels and callbacks of the screen, on the JVM through Robolectric. */
@RunWith(RobolectricTestRunner::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var notes by mutableStateOf(emptyList<Note>())
    private var draft by mutableStateOf("")
    private var adds = 0
    private val deleted = mutableListOf<Note>()

    private fun show() = compose.setContent {
        NotesScreen(notes, draft, { draft = it }, { adds++ }, { deleted += it })
    }

    @Test
    fun `typing and pressing Add reach the callbacks`() {
        show()
        compose.onNodeWithContentDescription("New note").performTextInput("Buy milk")
        compose.onNodeWithContentDescription("New note").assertTextEquals("Buy milk")
        compose.onNodeWithText("Add").performClick()
        compose.runOnIdle { assertEquals(1, adds) }
    }

    @Test
    fun `each note shows its text and its own delete button`() {
        notes = listOf(Note(2, "Call Bob"), Note(1, "Buy milk"))
        show()
        val first = compose.onNodeWithText("Call Bob").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(first.top < second.top)

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.runOnIdle { assertEquals(listOf(Note(1, "Buy milk")), deleted) }
    }

    @Test
    fun `a note added to a long list is visible`() {
        notes = (50L downTo 1L).map { Note(it, "note $it") }
        show()
        compose.onNodeWithText("note 50").assertIsDisplayed()

        notes = listOf(Note(51, "note 51")) + notes
        compose.onNodeWithText("note 51").assertIsDisplayed()
    }
}
