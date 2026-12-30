package com.example.notes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `adds a trimmed note and empties the field`() {
        add("  Buy milk ")
        waitForNote("Buy milk")
        field().assertTextEquals("")
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        field().assertTextEquals("   ")
        compose.onAllNodesWithContentDescription("Delete", substring = true).assertCountEquals(0)
    }

    @Test
    fun `shows the newest first`() {
        add("one")
        waitForNote("one")
        add("two")
        waitForNote("two")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `deletes the note`() {
        add("one")
        waitForNote("one")
        add("two")
        waitForNote("two")
        compose.onNodeWithContentDescription("Delete one").performClick()
        compose.waitUntil(5_000) { count("one") == 0 }
        compose.onNodeWithText("two").assertIsDisplayed()
    }

    @Test
    fun `pins a note, then unpins it`() {
        add("one")
        waitForNote("one")
        add("two")
        waitForNote("two")

        compose.onNodeWithContentDescription("Pin one").performClick()
        waitForDescription("Unpin one")
        compose.onNodeWithContentDescription("Pin one").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin two").assertIsDisplayed()
        assertTrue(top("one") < top("two"))

        compose.onNodeWithContentDescription("Unpin one").performClick()
        waitForDescription("Pin one")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `shows the note just pinned, and the note just added, in a long list`() {
        (1..20).forEach {
            add("note $it")
            compose.waitUntil(5_000) { isShown("note $it") }
        }
        // From the top, pins the lowest note on screen: it goes to the top, and is still shown
        val lowest = (1..20).first { isShown("note $it") }
        compose.onNodeWithContentDescription("Pin note $lowest").performClick()
        waitForDescription("Unpin note $lowest")
        compose.onNodeWithText("note $lowest").assertIsDisplayed()
        assertTrue(top("note $lowest") < top("note 20"))

        // From the bottom, adds a note
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("last")
        compose.waitUntil(5_000) { isShown("last") }
    }

    @Test
    fun `the sort button shows the current order, and switches it`() {
        listOf("banana", "Apple").forEach { add(it); waitForNote(it) }
        add("cherry")
        waitForNote("cherry")
        assertTrue(top("cherry") < top("Apple"))

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntil(5_000) { count("Sort: A-Z") == 1 }
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue(top("Apple") < top("banana") && top("banana") < top("cherry"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntil(5_000) { count("Sort: newest") == 1 }
        assertTrue(top("cherry") < top("Apple") && top("Apple") < top("banana"))
    }

    private fun isShown(text: String) = count(text) == 1 && compose.onNodeWithText(text).isDisplayed()

    private fun waitForDescription(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == 1
    }

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun add(text: String) {
        field().performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) = compose.waitUntil(5_000) { count(text) == 1 }

    private fun count(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
}
