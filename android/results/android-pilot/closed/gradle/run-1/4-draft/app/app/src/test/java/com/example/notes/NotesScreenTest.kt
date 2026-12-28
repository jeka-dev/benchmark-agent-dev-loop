package com.example.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var notes by mutableStateOf(emptyList<Note>())
    private var sortOrder by mutableStateOf(SortOrder.NEWEST)
    private val added = mutableListOf<String>()
    private val pinnings = mutableListOf<Pair<Long, Boolean>>()
    private val deleted = mutableListOf<Note>()

    private fun show(accept: Boolean = true) = compose.setContent { Screen(accept) }

    @Composable
    private fun Screen(accept: Boolean = true) {
        NotesScreen(
            state = NotesState(notes, sortOrder),
            onAdd = { added += it; accept },
            onSetPinned = { note, pinned -> pinnings += note.id to pinned },
            onDelete = { deleted += it },
            onSwitchSortOrder = { sortOrder = sortOrder.next() },
        )
    }

    private fun assertFieldText(expected: String) {
        compose.onNodeWithContentDescription("New note").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(expected)),
        )
    }

    @Test
    fun `Add submits the text then empties the field`() {
        show()
        compose.onNodeWithContentDescription("New note").performTextInput("Buy milk")
        assertFieldText("Buy milk")
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf("Buy milk"), added)
        assertFieldText("")
    }

    @Test
    fun `the field is left alone when the text is refused`() {
        show(accept = false)
        compose.onNodeWithContentDescription("New note").performTextInput("  ")
        compose.onNodeWithText("Add").performClick()
        assertFieldText("  ")
    }

    @Test
    fun `the notes are shown in order, each with its own delete button`() {
        notes = listOf(Note(2, "Call Ann"), Note(1, "Buy milk"))
        show()
        val first = compose.onNodeWithText("Call Ann").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(first.top < second.top)
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        assertEquals(listOf(Note(1, "Buy milk")), deleted)
    }

    @Test
    fun `the content descriptions are on the controls themselves`() {
        notes = listOf(Note(1, "Buy milk"))
        show()
        compose.onNodeWithContentDescription("New note", useUnmergedTree = true)
            .assert(hasSetTextAction())
        compose.onNodeWithContentDescription("Delete Buy milk", useUnmergedTree = true)
            .assertHasClickAction()
    }

    @Test
    fun `a new note is visible even when the list was scrolled down`() {
        notes = (50L downTo 1L).map { Note(it, "Note $it") }
        show()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        notes = listOf(Note(51, "Newest")) + notes
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible below pinned notes`() {
        val pinned = (60L downTo 1L).map { Note(it, "Note $it", pinned = it <= 30) }.sortedByDescending { it.pinned }
        notes = pinned
        show()
        notes = pinned.take(30) + Note(61, "Newest") + pinned.drop(30)
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `a note has a button to pin it, or to unpin it when it is pinned`() {
        notes = listOf(Note(1, "Buy milk", pinned = true), Note(2, "Call Ann"))
        show()
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Call Ann").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin Call Ann").performClick()
        assertEquals(listOf(1L to false, 2L to true), pinnings)
    }

    @Test
    fun `the sort button shows the current order`() {
        show()
        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
    }

    @Test
    fun `the start of the list is shown when the order changes`() {
        notes = (50L downTo 1L).map { Note(it, "Note $it") }
        show()
        notes = notes.reversed()
        sortOrder = SortOrder.ALPHABETICAL
        compose.onNodeWithText("Note 1").assertIsDisplayed()
    }

    @Test
    fun `the text being typed is kept when the activity or the process is restored`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Screen() }
        compose.onNodeWithContentDescription("New note").performTextInput("Buy milk")
        restoration.emulateSavedInstanceStateRestore()
        assertFieldText("Buy milk")
        assertEquals(emptyList<String>(), added)
    }
}
