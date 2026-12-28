package com.example.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the whole application, down to its database, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesAppTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() = (compose.activity.application as NotesApplication).database.close()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun waitForCount(text: String, count: Int) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
        waitForCount(text.trim(), 1)
    }

    @Test
    fun `starts empty`() {
        waitForCount("No notes yet", 1)
        field.assertTextEquals("")
    }

    @Test
    fun `adding shows the trimmed note and empties the field`() {
        add("  Buy milk  ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assertTextEquals("")
    }

    @Test
    fun `adding a blank text changes nothing`() {
        field.performTextInput("   ")
        compose.onNodeWithText("Add").performClick()
        waitForCount("No notes yet", 1)
        field.assertTextEquals("   ")
    }

    @Test
    fun `the newest note is above the others`() {
        add("First")
        add("Second")
        val first = compose.onNodeWithText("First").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Second").getUnclippedBoundsInRoot()
        assertTrue(second.bottom <= first.top)
    }

    @Test
    fun `a new note is visible even when the list was scrolled`() {
        repeat(20) { add("Note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("Newest")
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `the delete button deletes its note`() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        waitForCount("Buy milk", 0)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `the notes and the draft survive the recreation of the activity`() {
        add("Buy milk")
        field.performTextInput("Draft")
        compose.activityRule.scenario.recreate()
        waitForCount("Buy milk", 1)
        field.assertTextEquals("Draft")
    }

    private fun tap(description: String) = compose.onNodeWithContentDescription(description).performClick()

    private fun waitForButton(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == 1
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun `the pin button moves its note first, and unpin moves it back`() {
        add("Buy milk")
        add("Call Bob")
        tap("Pin Buy milk")
        waitForButton("Unpin Buy milk")
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.waitForIdle()
        assertTrue(top("Buy milk") < top("Call Bob"))
        tap("Unpin Buy milk")
        waitForButton("Pin Buy milk")
        compose.waitForIdle()
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `a new note is visible below many pinned ones`() {
        repeat(15) {
            add("Note $it")
            tap("Pin Note $it")
            waitForButton("Unpin Note $it")
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        add("Newest")
        compose.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `unpinning the first note does not scroll the list`() {
        repeat(20) { add("Note $it") }
        for (i in listOf(1, 0)) {
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
            tap("Pin Note $i")
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            waitForButton("Unpin Note $i")
        }
        tap("Unpin Note 1")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("Unpin Note 1").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("Note 0").assertIsDisplayed()
    }

    @Test
    fun `the sort button switches the order and shows it`() {
        for (text in listOf("banana", "Cherry", "apple", "Zoo")) add(text)
        tap("Pin Zoo")
        waitForButton("Unpin Zoo")

        compose.onNodeWithText("Sort: newest").performClick()
        waitForCount("Sort: A-Z", 1)
        compose.waitForIdle()
        assertInOrder("Zoo", "apple", "banana", "Cherry")

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForCount("Sort: newest", 1)
        compose.waitForIdle()
        assertInOrder("Zoo", "apple", "Cherry", "banana")
    }

    @Test
    fun `switching the order shows the top of the list`() {
        for (letter in 'a'..'t') add("Note $letter")
        compose.onNodeWithText("Sort: newest").performClick()
        waitForCount("Sort: A-Z", 1)
        compose.waitForIdle()
        compose.onNodeWithText("Note a").assertIsDisplayed()
    }

    private fun assertInOrder(vararg texts: String) =
        assertEquals(texts.toList(), texts.sortedBy { top(it) })
}
