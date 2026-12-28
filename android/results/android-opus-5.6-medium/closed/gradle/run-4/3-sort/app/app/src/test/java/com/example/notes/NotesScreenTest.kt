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
import com.example.notes.data.SortOrder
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
    private var sortOrder by mutableStateOf(SortOrder.NEWEST)

    @Before
    fun setUp() = compose.setContent {
        NotesScreen(
            state = NotesState(sortOrder.sort(notes), sortOrder),
            onAdd = { text ->
                if (text.isNotBlank()) notes = notes + Note(notes.size + 1L, text)
                text.isNotBlank()
            },
            onTogglePin = { note ->
                notes = notes - note + note.copy(pinned = !note.pinned)
            },
            onDelete = { notes = notes - it },
            onSwitchSortOrder = { sortOrder = sortOrder.next() },
        )
    }

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun assertAbove(upper: String, lower: String) = assertTrue(
        compose.onNodeWithText(upper).getUnclippedBoundsInRoot().bottom <=
            compose.onNodeWithText(lower).getUnclippedBoundsInRoot().top,
    )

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
        assertAbove("Second", "First")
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

    @Test
    fun `the pin button pins its note, then unpins it`() {
        add("Buy milk")
        add("Call Bob")

        compose.onNodeWithContentDescription("Pin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertAbove("Buy milk", "Call Bob")

        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin Buy milk").assertIsDisplayed()
        assertAbove("Call Bob", "Buy milk")
    }

    @Test
    fun `the top of the list stays in sight when a note is pinned or unpinned`() {
        notes = (50L downTo 1L).map { Note(it, "Note $it") }
        compose.onNodeWithContentDescription("Pin Note 48").performClick()
        compose.onNodeWithText("Note 48").assertIsDisplayed()

        notes = listOf(Note(1, "Note 1", pinned = true)) + (50L downTo 2L).map { Note(it, "Note $it") }
        compose.onNodeWithContentDescription("Unpin Note 1").performClick()
        compose.onNodeWithText("Note 50").assertIsDisplayed()
    }

    @Test
    fun `a note added below many pinned notes is shown`() {
        notes = (50L downTo 1L).map { Note(it, "Note $it", pinned = it > 10) }
        add("Latest")
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        add("apple")
        add("Banana")
        assertAbove("Banana", "apple")

        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertAbove("apple", "Banana")

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
        assertAbove("Banana", "apple")
    }

    @Test
    fun `switching the order shows the top of the list`() {
        notes = (10L..60L).map { Note(it, "Note $it") }
        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("Note 10").assertIsDisplayed()
        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.onNodeWithText("Note 60").assertIsDisplayed()
    }
}
