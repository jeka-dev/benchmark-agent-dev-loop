package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

    private var notes by mutableStateOf(emptyList<Note>())
    private var sortOrder by mutableStateOf(SortOrder.NEWEST)

    @Before
    fun setUp() = compose.setContent {
        NotesScreen(
            notes = notes,
            sortOrder = sortOrder,
            onToggleSortOrder = { sortOrder = sortOrder.next(); show(notes) },
            onAdd = { text -> text.isNotBlank().also { if (it) addNote(text) } },
            onTogglePinned = ::togglePinned,
            onDelete = { notes -= it },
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

    @Test
    fun `the button of a note pins it, then unpins it`() {
        compose.runOnIdle { addNote("Buy milk"); addNote("Call Bob") }

        button("Pin Buy milk").performClick()
        button("Pin Buy milk").assertDoesNotExist()
        button("Pin Call Bob").assertIsDisplayed()
        assertEquals(listOf("Buy milk", "Call Bob"), notes.map { it.text })

        button("Unpin Buy milk").performClick()
        button("Pin Buy milk").assertIsDisplayed()
        assertEquals(listOf("Call Bob", "Buy milk"), notes.map { it.text })
    }

    @Test
    fun `a new note is visible even below many pinned ones`() {
        compose.runOnIdle { repeat(50) { addNote("note $it") }; notes.take(30).forEach(::togglePinned) }

        compose.runOnIdle { addNote("newest") }

        compose.onNodeWithText("newest").assertIsDisplayed()
    }

    @Test
    fun `the list stays in place when a note is pinned or unpinned`() {
        compose.runOnIdle { repeat(50) { addNote("note $it") } }

        button("Pin note 47").performClick()
        compose.onNodeWithText("note 47").assertIsDisplayed()

        compose.runOnIdle { togglePinned(notes.last()) }
        button("Unpin note 47").performClick()
        button("Unpin note 0").assertIsDisplayed().performClick()
        compose.onNodeWithText("note 49").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
    }

    @Test
    fun `the list is shown from its start in another order`() {
        compose.runOnIdle { (10..59).forEach { addNote("note $it") } }
        compose.onNodeWithText("note 59").assertIsDisplayed()

        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("note 10").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible at its alphabetical place`() {
        compose.runOnIdle { (10..59).forEach { addNote("note $it") } }
        compose.onNodeWithText("Sort: newest").performClick()

        compose.runOnIdle { addNote("note 40 bis") }

        compose.onNodeWithText("note 40 bis").assertIsDisplayed()
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun button(description: String) =
        compose.onNode(hasContentDescription(description) and hasClickAction(), useUnmergedTree = true)

    private fun addNote(text: String) = show(notes + Note(id = (notes.maxOfOrNull { it.id } ?: 0) + 1, text = text))

    private fun togglePinned(note: Note) = show(notes - note + note.copy(pinned = !note.pinned))

    private fun show(all: List<Note>) {
        notes = sortOrder.sort(all)
    }
}
