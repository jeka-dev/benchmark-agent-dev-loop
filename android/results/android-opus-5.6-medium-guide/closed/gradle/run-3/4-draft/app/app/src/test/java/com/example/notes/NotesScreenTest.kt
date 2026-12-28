package com.example.notes

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The screen, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val notes = mutableStateOf(emptyList<Note>())
    private val sortOrder = mutableStateOf<SortOrder?>(SortOrder.NEWEST)
    private val added = mutableListOf<String>()
    private val toggled = mutableListOf<Note>()
    private val deleted = mutableListOf<Note>()

    private fun show(vararg initial: Note, accept: Boolean = true) {
        notes.value = initial.toList()
        compose.setContent {
            NotesScreen(
                notes = notes.value,
                sortOrder = sortOrder.value,
                onSwitchSortOrder = { sortOrder.value = sortOrder.value?.next() },
                onAdd = { added += it; accept },
                onTogglePin = { toggled += it },
                onDelete = { deleted += it },
            )
        }
    }

    private val field get() = compose.onNodeWithContentDescription("New note")

    @Test
    fun `adding a note empties the field`() {
        show()
        field.assert(hasSetTextAction()).performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()
        field.assertTextEquals("")
        assertEquals(listOf("Buy milk"), added)
    }

    @Test
    fun `a refused text stays in the field`() {
        show(accept = false)
        field.performTextInput("  ")
        compose.onNodeWithText("Add").performClick()
        field.assertTextEquals("  ")
    }

    @Test
    fun `the notes are shown in order, each with its delete button`() {
        val milk = Note(2, "Buy milk")
        val bread = Note(1, "Buy 100% rye bread")
        show(milk, bread)
        val top = compose.onNodeWithText("Buy milk").assertIsDisplayed().getUnclippedBoundsInRoot()
        val bottom = compose.onNodeWithText("Buy 100% rye bread").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(top.bottom <= bottom.top)

        compose.onNodeWithContentDescription("Delete Buy 100% rye bread").performClick()
        assertEquals(listOf(bread), deleted)
    }

    @Test
    fun `an added note is visible, wherever the list was scrolled`() {
        val old = (50L downTo 1L).map { Note(it, "Note $it") }
        show(*old.toTypedArray())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        notes.value = listOf(Note(51, "Newest")) + old
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `an added note is visible below many pinned notes`() {
        val pinned = (50L downTo 1L).map { Note(it, "Note $it", pinned = true) }
        show(*pinned.toTypedArray())
        notes.value = pinned + Note(51, "Newest")
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `the button pins a note, or unpins a pinned one`() {
        val milk = Note(1, "Buy milk", pinned = true)
        val bread = Note(2, "Buy bread")
        show(milk, bread)
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Buy bread").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin Buy bread").performClick()
        assertEquals(listOf(milk, bread), toggled)
    }

    @Test
    fun `the top of the list stays visible when a note is pinned, then unpinned`() {
        val unpinned = (50L downTo 1L).map { Note(it, "Note $it") }
        show(*unpinned.toTypedArray())
        notes.value = listOf(Note(48, "Note 48", pinned = true)) + unpinned.filterNot { it.id == 48L }
        compose.onNodeWithText("Note 48").assertIsDisplayed()
        notes.value = unpinned
        compose.onNodeWithText("Note 50").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        show()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed().performClick()
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        compose.onNodeWithText("Sort: A-Z").assertIsDisplayed().performClick()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
    }

    @Test
    fun `an added note is visible in the middle of the list`() {
        val old = (150L downTo 101L).map { Note(it, "Note $it") }
        show(*old.toTypedArray())
        notes.value = old.take(30) + Note(151, "Newest") + old.drop(30)
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }
}
