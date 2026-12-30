package com.example.notes

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    /** The empty activity that hosts the screen under test: only the tests need it, so it's not in the manifest. */
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            shadowOf(context.packageManager)
                .addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val notes = mutableStateOf(emptyList<Note>())
    private val added = mutableListOf<String>()
    private val deleted = mutableListOf<Note>()
    private val toggled = mutableListOf<Note>()
    private val sortOrder = mutableStateOf(SortOrder.NEWEST)

    private fun show(vararg initial: Note, accept: Boolean = true) {
        notes.value = initial.toList()
        compose.setContent {
            NotesScreen(
                NotesState(notes.value, sortOrder.value),
                onAdd = { added += it; accept },
                onDelete = { deleted += it },
                onTogglePinned = { toggled += it },
                onToggleSortOrder = { sortOrder.value = sortOrder.value.next() },
            )
        }
    }

    @Test
    fun `Add gives the text, then empties the field`() {
        show()
        field().performTextInput("Buy milk")
        compose.onNodeWithText("Add").performClick()
        assertEquals(listOf("Buy milk"), added)
        assertEquals("", fieldText())
    }

    @Test
    fun `Add leaves the field as it is when the text is refused`() {
        show(accept = false)
        field().performTextInput("  ")
        compose.onNodeWithText("Add").performClick()
        assertEquals("  ", fieldText())
    }

    @Test
    fun `shows the notes in the given order`() {
        show(Note(2, "two"), Note(1, "one"))
        val (two, one) = listOf("two", "one").map { compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode() }
        assertTrue(two.positionInRoot.y < one.positionInRoot.y)
    }

    @Test
    fun `the button of a note deletes this note`() {
        show(Note(2, "100% done"), Note(1, "Buy milk"))
        compose.onNodeWithContentDescription("Delete 100% done").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        assertEquals(listOf(Note(1, "Buy milk")), deleted)
    }

    @Test
    fun `shows a note just added, even when the list was scrolled`() {
        val many = (50L downTo 1L).map { Note(it, "note $it") }
        show(*many.toTypedArray())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        notes.value = listOf(Note(51, "latest")) + many
        compose.onNodeWithText("latest").assertIsDisplayed()
    }

    @Test
    fun `each note has a button to pin it, or to unpin it when it is pinned`() {
        val pinned = Note(1, "Buy milk", pinned = true)
        val other = Note(2, "100% done")
        show(pinned, other)
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin 100% done").assertDoesNotExist()
        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.onNodeWithContentDescription("Pin 100% done").performClick()
        assertEquals(listOf(pinned, other), toggled)
    }

    @Test
    fun `shows a note just pinned, when the list is at the top`() {
        val many = (50L downTo 1L).map { Note(it, "note $it") }
        show(*many.toTypedArray())
        val pinned = many[2].copy(pinned = true)
        notes.value = listOf(pinned) + (many - many[2])
        compose.onNodeWithContentDescription("Unpin note 48").assertIsDisplayed()
    }

    @Test
    fun `shows a note just added, even below many pinned notes`() {
        val pinned = (50L downTo 1L).map { Note(it, "note $it", pinned = true) }
        show(*pinned.toTypedArray())
        notes.value = pinned + Note(51, "latest")
        compose.onNodeWithText("latest").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and switches at each press`() {
        show()
        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
    }

    @Test
    fun `shows the top of the list when the order changes`() {
        show(*(50L downTo 1L).map { Note(it, "note $it") }.toTypedArray())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("note 50").assertIsDisplayed()
    }

    /** What Android does when the phone is rotated, or when it stops the process then restores the application. */
    @Test
    fun `keeps the text being typed when the screen is restored`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NotesScreen(
                NotesState(emptyList(), SortOrder.NEWEST),
                onAdd = { true },
                onDelete = {},
                onTogglePinned = {},
                onToggleSortOrder = {},
            )
        }
        field().performTextInput("Buy milk")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals("Buy milk", fieldText())
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text
}
