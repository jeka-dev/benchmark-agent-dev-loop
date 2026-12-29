package com.example.notes

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val notes = mutableStateListOf<Note>()

    @Before
    fun setUp() = compose.setContent {
        NotesScreen(
            notes = notes,
            onAdd = { text -> text.isNotBlank().also { if (it) addNote(text) } },
            onDelete = { notes.remove(it) },
        )
    }

    @Test
    fun `adding a note shows it and empties the field`() {
        field().performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()

        field().assertTextEquals("")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
    }

    @Test
    fun `a rejected text stays in the field`() {
        field().performTextInput("  ")
        compose.onNodeWithText("Add").performClick()

        field().assertTextEquals("  ")
        assertTrue(notes.isEmpty())
    }

    @Test
    fun `the delete button removes its note`() {
        compose.runOnIdle { addNote("Buy milk"); addNote("100% done") }

        compose.onNode(hasContentDescription("Delete Buy milk") and hasClickAction()).performClick()

        compose.onAllNodesWithContentDescription("Delete Buy milk").assertCountEquals(0)
        assertEquals(listOf("100% done"), notes.map { it.text })
    }

    @Test
    fun `a new note is visible even when the list was scrolled`() {
        compose.runOnIdle { repeat(50) { addNote("note $it") } }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)

        compose.runOnIdle { addNote("newest") }

        compose.onNodeWithText("newest").assertIsDisplayed()
    }

    @Test
    fun `the description is on the delete button itself, not on its icon`() {
        compose.runOnIdle { addNote("Buy milk") }

        compose.onNode(hasContentDescription("Delete Buy milk") and hasClickAction(), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun addNote(text: String) = notes.add(0, Note(id = (notes.maxOfOrNull { it.id } ?: 0) + 1, text = text))
}
