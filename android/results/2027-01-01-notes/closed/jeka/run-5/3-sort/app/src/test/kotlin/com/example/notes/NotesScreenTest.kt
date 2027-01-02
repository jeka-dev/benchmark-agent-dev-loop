package com.example.notes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val field get() = rule.onNodeWithContentDescription("New note")

    private fun type(text: String) = field.performTextInput(text)

    private fun clickAdd() = rule.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        type(text)
        clickAdd()
        rule.waitUntilAtLeastOneExists(hasContentDescription("Delete ${text.trim()}"), 10_000)
    }

    private fun assertNoteCount(count: Int) =
        rule.onAllNodesWithContentDescription("Delete ", substring = true).assertCountEquals(count)

    @Test
    fun `starts empty`() {
        field.assertTextEquals("")
        assertNoteCount(0)
    }

    @Test
    fun `Add shows the trimmed note and empties the field`() {
        add("  Buy milk ")
        rule.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assertTextEquals("")
    }

    @Test
    fun `Add does nothing when the text is blank`() {
        type("   ")
        clickAdd()
        rule.waitForIdle()
        field.assertTextEquals("   ")
        assertNoteCount(0)
    }

    @Test
    fun `the newest note is above, and Delete removes only its note`() {
        add("Buy milk")
        add("Call Bob")
        val newest = rule.onNodeWithText("Call Bob").getUnclippedBoundsInRoot()
        val oldest = rule.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(newest.top < oldest.top)

        rule.onNodeWithContentDescription("Delete Buy milk").performClick()
        rule.waitUntilDoesNotExist(hasText("Buy milk"), 10_000)
        rule.onNodeWithText("Call Bob").assertIsDisplayed()
        assertNoteCount(1)
    }

    @Test
    fun `a new note is visible even when the list is longer than the screen`() {
        (1..20).forEach { add("Note $it") }
        rule.onNodeWithText("Note 20").assertIsDisplayed()
    }

    @Test
    fun `the notes and the text being typed survive the recreation of the activity`() {
        add("Buy milk")
        type("Draft")
        rule.activityRule.scenario.recreate()
        rule.waitUntilAtLeastOneExists(hasText("Buy milk"), 10_000)
        field.assertTextEquals("Draft")
    }

    private fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun pin(text: String) {
        rule.onNodeWithContentDescription("Pin $text").performClick()
        rule.waitUntilAtLeastOneExists(hasContentDescription("Unpin $text"), 10_000)
    }

    @Test
    fun `Pin moves the note to the top, and Unpin moves it back`() {
        add("Buy milk")
        add("Call Bob")

        pin("Buy milk")
        rule.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertTrue(top("Buy milk") < top("Call Bob"))

        rule.onNodeWithContentDescription("Unpin Buy milk").performClick()
        rule.waitUntilAtLeastOneExists(hasContentDescription("Pin Buy milk"), 10_000)
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `a note pinned from the top of a long list stays visible`() {
        (1..20).forEach { add("Note $it") }
        pin("Note 18")
        rule.onNodeWithText("Note 18").assertIsDisplayed()
        assertTrue(top("Note 18") < top("Note 20"))
    }

    @Test
    fun `a new note is visible even when the pinned ones fill the screen`() {
        val dao = (rule.activity.application as NotesApplication).database.noteDao()
        runBlocking { (1..15).forEach { dao.insert(Note(text = "Note $it", pinned = true)) } }
        rule.waitUntilAtLeastOneExists(hasText("Note 15"), 10_000)
        rule.onNodeWithText("Note 15").assertIsDisplayed()

        add("Last")
        rule.onNodeWithText("Last").assertIsDisplayed()
    }

    private fun pressSort(current: String, next: String) {
        rule.waitUntilAtLeastOneExists(hasText(current), 10_000)
        rule.onNodeWithText(current).performClick()
        rule.waitUntilAtLeastOneExists(hasText(next), 10_000)
        rule.onNodeWithText(current).assertDoesNotExist()
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        add("apple")
        add("Banana")
        assertTrue(top("Banana") < top("apple"))

        pressSort("Sort: newest", "Sort: A-Z")
        assertTrue(top("apple") < top("Banana"))

        pressSort("Sort: A-Z", "Sort: newest")
        assertTrue(top("Banana") < top("apple"))
    }

    @Test
    fun `in a long list, a new note is visible at its place, and changing the order goes back to the top`() {
        ('a'..'t').forEach { add("Note $it") }
        pressSort("Sort: newest", "Sort: A-Z")
        rule.onNodeWithText("Note a").assertIsDisplayed()

        add("Note z")
        rule.onNodeWithText("Note z").assertIsDisplayed()

        pressSort("Sort: A-Z", "Sort: newest")
        rule.onNodeWithText("Note z").assertIsDisplayed()
        rule.onNodeWithText("Note t").assertIsDisplayed()
        assertTrue(top("Note z") < top("Note t"))
    }
}
