package com.example.notes

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotesScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val notes = mutableStateOf(emptyList<Note>())
    private val added = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()
    private var accepts = true

    @Before
    fun setUp() {
        compose.setContent {
            NotesScreen(notes.value, onAdd = { added += it; accepts }, onDelete = { deleted += it })
        }
    }

    @Test
    fun `Add gives the text, then empties the field`() {
        field().performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()

        assertEquals(listOf("Buy milk"), added)
        field().assert(hasInput(""))
    }

    @Test
    fun `a refused text stays in the field`() {
        accepts = false
        field().performTextInput("  ")
        compose.onNodeWithText("Add").performClick()

        field().assert(hasInput("  "))
    }

    @Test
    fun `the notes are shown in order`() {
        notes.value = listOf(Note(2, "two"), Note(1, "one"))

        val two = compose.onNodeWithText("two").assertIsDisplayed().getUnclippedBoundsInRoot()
        val one = compose.onNodeWithText("one").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(two.bottom <= one.top)
    }

    @Test
    fun `the button of a note deletes that note`() {
        notes.value = listOf(Note(2, "Call Bob"), Note(1, "Buy milk"))
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()

        assertEquals(listOf(Note(1, "Buy milk")), deleted)
    }

    @Test
    fun `a new note is shown even when the list is longer than the screen`() {
        notes.value = (50L downTo 1L).map { Note(it, "note $it") }
        compose.onNodeWithText("note 50").assertIsDisplayed()

        notes.value = listOf(Note(51, "note 51")) + notes.value
        compose.onNodeWithText("note 51").assertIsDisplayed()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun hasInput(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
