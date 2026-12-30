package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun add(text: String) {
        field().performTextInput(text)
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilAtLeastOneExists(hasText(text.trim()), 5_000)
    }

    @Test
    fun `starts empty`() {
        compose.waitUntilAtLeastOneExists(hasText("No notes yet"), 5_000)
        assertEquals("", fieldText())
    }

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        field().performTextInput("   ")
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilAtLeastOneExists(hasText("No notes yet"), 5_000)
        assertEquals("   ", fieldText())
    }

    @Test
    fun `shows the newest note first, even when the list is longer than the screen`() {
        (1..15).forEach { add("Note $it.") }
        compose.onNodeWithText("Note 15.").assertIsDisplayed()
        val newest = compose.onNodeWithText("Note 15.").getUnclippedBoundsInRoot()
        val previous = compose.onNodeWithText("Note 14.").getUnclippedBoundsInRoot()
        assertTrue(newest.top < previous.top)
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), 5_000)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    private fun click(description: String, expected: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(expected), 5_000)
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun `pins a note above the others, then unpins it`() {
        add("Buy milk")
        add("Call Bob")
        click("Pin Buy milk", expected = "Unpin Buy milk")
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertTrue(top("Buy milk") < top("Call Bob"))

        click("Unpin Buy milk", expected = "Pin Buy milk")
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `shows the note just pinned, and the one just added, when the list is longer than the screen`() {
        (1..15).forEach { add("Note $it.") }
        click("Pin Note 14.", expected = "Unpin Note 14.")
        compose.onNodeWithText("Note 14.").assertIsDisplayed()
        assertTrue(top("Note 14.") < top("Note 15."))

        add("Note 16.")
        compose.onNodeWithText("Note 14.").assertIsDisplayed()
        compose.onNodeWithText("Note 16.").assertIsDisplayed()
        assertTrue(top("Note 16.") < top("Note 15."))
    }

    @Test
    fun `shows the note just added when the pinned notes fill the screen`() {
        val dao = (compose.activity.application as NotesApplication).database.noteDao()
        runBlocking { (1..15).forEach { dao.insert(Note(text = "Pinned $it.", pinned = true)) } }
        compose.waitUntilAtLeastOneExists(hasText("Pinned 15."), 5_000)
        add("Last")
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    private fun switchSort(from: String, to: String) {
        compose.waitUntilAtLeastOneExists(hasText(from), 5_000)
        compose.onNodeWithText(from).performClick()
        compose.waitUntilAtLeastOneExists(hasText(to), 5_000)
    }

    @Test
    fun `switches the sort order, the pinned notes staying first`() {
        listOf("banana", "Apple", "cherry", "zoo").forEach { add(it) }
        click("Pin zoo", expected = "Unpin zoo")
        fun shown() = listOf("banana", "Apple", "cherry", "zoo").sortedBy { top(it) }
        assertEquals(listOf("zoo", "cherry", "Apple", "banana"), shown())

        switchSort("Sort: newest", "Sort: A-Z")
        assertEquals(listOf("zoo", "Apple", "banana", "cherry"), shown())

        switchSort("Sort: A-Z", "Sort: newest")
        assertEquals(listOf("zoo", "cherry", "Apple", "banana"), shown())
    }

    @Test
    fun `shows the top of the list when the order changes, and the note just added wherever it is`() {
        (11..25).forEach { add("Note $it.") }
        switchSort("Sort: newest", "Sort: A-Z")
        compose.onNodeWithText("Note 11.").assertIsDisplayed()
        add("Zoo")
        compose.onNodeWithText("Zoo").assertIsDisplayed()
        switchSort("Sort: A-Z", "Sort: newest")
        compose.onNodeWithText("Zoo").assertIsDisplayed()
        compose.onNodeWithText("Note 25.").assertIsDisplayed()
    }
}
