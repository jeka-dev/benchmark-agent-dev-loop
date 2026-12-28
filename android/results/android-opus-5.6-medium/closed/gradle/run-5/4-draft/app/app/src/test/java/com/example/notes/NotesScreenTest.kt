package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule
    val compose = createComposeRule()
    private val restoration = StateRestorationTester(compose)

    private val notes = mutableStateListOf<Note>()
    private var nextId = 1L
    private var sortOrder by mutableStateOf(SortOrder.NEWEST)

    @Before
    fun setUp() = restoration.setContent {
        NotesScreen(
            state = NotesState(
                notes.sortedWith(compareBy({ !it.pinned }, { -it.id })).inOrder(sortOrder),
                sortOrder,
            ),
            onAdd = { text -> text.isNotBlank().also { if (it) prepend(text) } },
            onToggleSortOrder = { sortOrder = sortOrder.next() },
            onTogglePinned = { notes[notes.indexOf(it)] = it.copy(pinned = !it.pinned) },
            onDelete = { notes.remove(it) },
        )
    }

    @Test
    fun `adding shows the note and empties the field`() {
        type("Buy milk")
        assertField("Buy milk")
        clickAdd()
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun `a refused text stays in the field`() {
        type("   ")
        clickAdd()
        assertTrue(notes.isEmpty())
        assertField("   ")
    }

    /** As after a rotation, or when Android stops the process then restores it. */
    @Test
    fun `the text being typed is kept when the screen is restored`() {
        type("Draft")
        restoration.emulateSavedInstanceStateRestore()
        assertField("Draft")
        clickAdd()
        compose.onNodeWithText("Draft").assertIsDisplayed()
    }

    @Test
    fun `the delete button of a note deletes that note`() {
        prepend("Buy milk")
        prepend("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.onNodeWithText("Buy milk").assertDoesNotExist()
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible above the others, even in a long list`() {
        repeat(50) { prepend("Note $it") }
        compose.waitForIdle()
        type("Latest")
        clickAdd()
        compose.onNodeWithText("Latest").assertIsDisplayed()
        assertTrue(top("Latest") < top("Note 49"))
    }

    @Test
    fun `the pin button pins the note, then unpins it`() {
        prepend("Buy milk")
        prepend("Call Bob")
        clickButton("Pin Buy milk")
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertTrue(top("Buy milk") < top("Call Bob"))
        clickButton("Unpin Buy milk")
        compose.onNodeWithContentDescription("Pin Buy milk").assertIsDisplayed()
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `a note pinned from the top of a long list stays visible`() {
        repeat(50) { prepend("Note $it") }
        clickButton("Pin Note 47")
        compose.onNodeWithText("Note 47").assertIsDisplayed()
        assertTrue(top("Note 47") < top("Note 49"))
    }

    @Test
    fun `a new note is visible, even below many pinned ones`() {
        repeat(50) { notes.add(0, Note(nextId++, "Pinned $it", pinned = true)) }
        compose.waitForIdle()
        type("Latest")
        clickAdd()
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        prepend("apple")
        prepend("Banana")
        assertTrue(top("Banana") < top("apple"))
        compose.onNodeWithText("Sort: newest").performClick()
        assertTrue(top("apple") < top("Banana"))
        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.onNodeWithText("Sort: newest").assertIsDisplayed()
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun `another order is shown from its top`() {
        repeat(50) { prepend("Note ${10 + it}") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(25)
        compose.onNodeWithText("Sort: newest").performClick()
        compose.onNodeWithText("Note 10").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible at its alphabetical place`() {
        repeat(50) { prepend("Note ${10 + it}") }
        compose.onNodeWithText("Sort: newest").performClick()
        type("Note 35b")
        clickAdd()
        compose.onNodeWithText("Note 35b").assertIsDisplayed()
    }

    private fun prepend(text: String) = notes.add(0, Note(nextId++, text))

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun type(text: String) = field().performTextInput(text)

    private fun clickButton(description: String) =
        compose.onNodeWithContentDescription(description).performClick()

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun assertField(text: String) {
        field().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)),
        )
    }
}
