package com.example.notes

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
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
    private val restoration = StateRestorationTester(compose)

    private val notes = mutableStateOf(emptyList<Note>())
    private val sortOrder = mutableStateOf(SortOrder.NEWEST)
    private var switches = 0
    private val submitted = mutableListOf<String>()
    private val toggled = mutableListOf<Note>()
    private val deleted = mutableListOf<Note>()
    private var accept = true

    @Before
    fun setUp() = restoration.setContent {
        NotesScreen(
            state = NotesState(notes.value, sortOrder.value),
            onAdd = { submitted += it; accept },
            onSwitchSortOrder = { switches++ },
            onTogglePin = { toggled += it },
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
    fun `the text being typed is kept when only the saved state is left, as after a process death`() {
        field().performTextInput("Buy mi")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals("Buy mi", fieldText())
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
    fun `the pin button tells whether the note is pinned`() {
        val milk = Note(1, "Buy milk", pinned = true)
        val bread = Note(2, "Buy bread")
        notes.value = listOf(milk, bread)
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Buy bread").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin Buy bread").performClick()
        assertEquals(listOf(milk, bread), toggled)
    }

    @Test
    fun `the sort button shows the current order`() {
        compose.onNodeWithText("Sort: newest").performClick()
        assertEquals(1, switches)
        sortOrder.value = SortOrder.ALPHABETICAL
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        compose.onNodeWithText("Sort: A-Z").performClick()
        assertEquals(2, switches)
    }

    @Test
    fun `changing the order goes back to the top`() {
        notes.value = (50L downTo 1L).map { Note(it, "note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        notes.value = notes.value.reversed()
        sortOrder.value = SortOrder.ALPHABETICAL
        compose.onNodeWithText("note 1").assertIsDisplayed()
    }

    @Test
    fun `a note pinned from the top of the list stays in sight`() {
        val before = (50L downTo 1L).map { Note(it, "note $it") }
        notes.value = before
        compose.onNodeWithText("note 50").assertIsDisplayed()
        notes.value = listOf(before[2].copy(pinned = true)) + (before - before[2])
        compose.onNodeWithText("note 48").assertIsDisplayed()
    }

    @Test
    fun `pinning the first visible note does not scroll to the top`() {
        val before = (50L downTo 1L).map { Note(it, "note $it") }
        notes.value = before
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        notes.value = listOf(before[30].copy(pinned = true)) + (before - before[30])
        compose.onNodeWithText("note 19").assertIsDisplayed()
    }

    @Test
    fun `a new note is scrolled into view below many pinned notes`() {
        val pinned = (30L downTo 1L).map { Note(it, "note $it", pinned = true) }
        notes.value = pinned
        compose.onNodeWithText("note 30").assertIsDisplayed()
        notes.value = pinned + Note(31, "note 31")
        compose.onNodeWithText("note 31").assertIsDisplayed()
    }

    @Test
    fun `starts at the top, with the pinned notes`() {
        compose.waitForIdle()
        notes.value = (30L downTo 1L).map { Note(it, "note $it", pinned = true) } + Note(31, "note 31")
        compose.onNodeWithText("note 30").assertIsDisplayed()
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
