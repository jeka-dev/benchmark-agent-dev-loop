package com.example.notes

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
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
    private val sortOrder = mutableStateOf(SortOrder.NEWEST)
    private var switches = 0
    private val added = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()
    private val pinnings = mutableListOf<Pair<Note, Boolean>>()
    private var accepts = true

    @Before
    fun setUp() {
        compose.setContent {
            NotesScreen(
                notes = notes.value,
                sortOrder = sortOrder.value,
                onSwitchSortOrder = { switches++ },
                onAdd = { added += it; accepts },
                onSetPinned = { note, pinned -> pinnings += note to pinned },
                onDelete = { deleted += it },
            )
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

    @Test
    fun `the button of a note pins it, or unpins it when it is pinned`() {
        val pinned = Note(1, "Buy milk", pinned = true)
        val other = Note(2, "Call Bob")
        notes.value = listOf(pinned, other)
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Call Bob").assertDoesNotExist()

        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin Call Bob").performClick()

        assertEquals(listOf(pinned to false, other to true), pinnings)
    }

    @Test
    fun `a new note is shown below a few pinned notes, which stay visible`() {
        val pinned = Note(1, "pinned", pinned = true)
        val others = (50L downTo 2L).map { Note(it, "note $it") }
        notes.value = listOf(pinned) + others
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)

        notes.value = listOf(pinned, Note(51, "note 51")) + others
        compose.onNodeWithText("note 51").assertIsDisplayed()
        compose.onNodeWithText("pinned").assertIsDisplayed()
    }

    @Test
    fun `a new note is shown below more pinned notes than the screen holds`() {
        val pinned = (50L downTo 1L).map { Note(it, "note $it", pinned = true) }
        notes.value = pinned
        compose.onNodeWithText("note 50").assertIsDisplayed()

        notes.value = pinned + Note(51, "note 51")
        compose.onNodeWithText("note 51").assertIsDisplayed()
    }

    @Test
    fun `the top of the list stays visible when a note is pinned, then unpinned`() {
        val before = (50L downTo 1L).map { Note(it, "note $it") }
        notes.value = before
        compose.onNodeWithText("note 50").assertIsDisplayed()

        notes.value = listOf(Note(30, "note 30", pinned = true)) + before.filter { it.id != 30L }
        compose.onNodeWithText("note 30").assertIsDisplayed()

        notes.value = before
        compose.onNodeWithText("note 50").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        compose.onNodeWithText("Sort: newest").assertIsDisplayed().performClick()
        assertEquals(1, switches)

        sortOrder.value = SortOrder.ALPHABETICAL
        compose.onNodeWithText("Sort: A-Z").assertIsDisplayed().performClick()
        assertEquals(2, switches)
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
    }

    @Test
    fun `another order is shown from its start`() {
        notes.value = (50L downTo 1L).map { Note(it, "note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(25)

        sortOrder.value = SortOrder.ALPHABETICAL
        notes.value = notes.value.reversed()
        compose.onNodeWithText("note 1").assertIsDisplayed()
    }

    @Test
    fun `the stored notes are shown from the start of the list, wherever the newest is`() {
        sortOrder.value = SortOrder.ALPHABETICAL
        notes.value = (1L..50L).map { Note(it, "note $it") }
        compose.onNodeWithText("note 1").assertIsDisplayed()
    }

    @Test
    fun `a new note is shown at its place in the A-Z order`() {
        sortOrder.value = SortOrder.ALPHABETICAL
        val others = (1L..50L).map { Note(it, "note $it") }
        notes.value = others
        compose.onNodeWithText("note 1").assertIsDisplayed()

        notes.value = others.take(30) + Note(51, "new") + others.drop(30)
        compose.onNodeWithText("new").assertIsDisplayed()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun hasInput(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
}
