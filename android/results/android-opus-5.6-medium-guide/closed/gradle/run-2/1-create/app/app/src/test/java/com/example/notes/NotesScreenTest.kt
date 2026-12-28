package com.example.notes

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Compose screen, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val notes = mutableStateOf(emptyList<Note>())
    private val submitted = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()
    private var accept = true

    @Before
    fun setUp() = compose.setContent {
        NotesScreen(
            notes = notes.value,
            onAdd = { submitted += it; accept },
            onDelete = { deleted += it },
        )
    }

    @Test
    fun `add submits the text and empties the field`() {
        field().performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf("Buy milk"), submitted)
        assertEquals("", fieldText())
    }

    @Test
    fun `add leaves the field alone when the text is refused`() {
        accept = false
        field().performTextInput("  ")
        compose.onNodeWithText("Add").performClick()
        assertEquals("  ", fieldText())
    }

    @Test
    fun `each note is shown with its own delete button`() {
        val milk = Note(1, "Buy milk")
        val bread = Note(2, "Buy bread")
        notes.value = listOf(bread, milk)
        compose.onNodeWithText("Buy bread").assertIsDisplayed()
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        assertEquals(listOf(milk), deleted)
    }

    @Test
    fun `a new note is scrolled into view`() {
        notes.value = (50L downTo 1L).map { Note(it, "note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        notes.value = listOf(Note(51, "note 51")) + notes.value
        compose.onNodeWithText("note 51").assertIsDisplayed()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text
}
