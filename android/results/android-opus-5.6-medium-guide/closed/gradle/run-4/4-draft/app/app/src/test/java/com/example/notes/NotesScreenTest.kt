package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the activity to the database, on the JVM thanks to Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val field get() = rule.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun waitForText(text: String, count: Int = 1) = rule.waitUntil(5_000) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }

    private fun add(text: String) {
        field.performTextInput(text)
        rule.onNodeWithText("Add").performClick()
    }

    private fun top(text: String) =
        rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `starts empty`() {
        waitForText("No notes yet")
        assertEquals("", fieldText())
        rule.onAllNodes(hasContentDescription("Delete ", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `adding trims the note and empties the field`() {
        add("  Buy milk  ")
        waitForText("Buy milk")
        assertEquals("", fieldText())
        rule.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
    }

    @Test
    fun `adding a blank text does nothing`() {
        add("   ")
        waitForText("No notes yet")
        assertEquals("   ", fieldText())
    }

    @Test
    fun `newest note is on top and delete removes only its own note`() {
        add("First")
        waitForText("First")
        add("Second")
        waitForText("Second")
        assertTrue(top("Second") < top("First"))

        rule.onNodeWithContentDescription("Delete Second").performClick()
        waitForText("Second", count = 0)
        rule.onNodeWithText("First").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible even when the list was scrolled`() {
        repeat(20) {
            add("Note $it.")
            waitForText("Note $it.")
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("Latest")
        waitForText("Latest")
        rule.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun `notes and typed text survive recreating the activity`() {
        add("Kept")
        waitForText("Kept")
        field.performTextInput("Draft")
        rule.activityRule.scenario.recreate()
        waitForText("Kept")
        assertEquals("Draft", fieldText())
    }

    private fun waitForButton(description: String) = rule.waitUntil(5_000) {
        rule.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().size == 1
    }

    private fun click(description: String) =
        rule.onNodeWithContentDescription(description).performClick()

    @Test
    fun `pin moves a note on top and becomes unpin, and back`() {
        add("First")
        waitForText("First")
        add("Second")
        waitForText("Second")

        click("Pin First")
        waitForButton("Unpin First")
        rule.onAllNodes(hasContentDescription("Pin First")).assertCountEquals(0)
        rule.onNodeWithContentDescription("Pin Second").assertIsDisplayed()
        assertTrue(top("First") < top("Second"))

        click("Unpin First")
        waitForButton("Pin First")
        assertTrue(top("Second") < top("First"))
    }

    @Test
    fun `the list stays at the top when a note is pinned or unpinned`() {
        repeat(20) {
            add("Note $it.")
            waitForText("Note $it.")
        }
        click("Pin Note 17.")
        waitForButton("Unpin Note 17.")
        rule.onNodeWithText("Note 17.").assertIsDisplayed()

        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        click("Pin Note 0.")
        rule.waitForIdle()
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        waitForButton("Unpin Note 0.")
        assertTrue(top("Note 17.") < top("Note 0."))

        click("Unpin Note 17.")
        waitForButton("Pin Note 17.")
        rule.onNodeWithText("Note 0.").assertIsDisplayed()
        rule.onNodeWithText("Note 19.").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible even when pinned notes fill the screen`() {
        repeat(12) {
            add("Note $it.")
            waitForText("Note $it.")
            click("Pin Note $it.")
            // The pinned note goes to the top, which may be scrolled out of sight.
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            waitForButton("Unpin Note $it.")
        }
        add("Latest")
        waitForText("Latest")
        rule.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun `the sort button switches the order, pinned notes staying first`() {
        waitForText("Sort: newest")
        listOf("Banana", "apple", "Zoo").forEach {
            add(it)
            waitForText(it)
        }
        click("Pin Zoo")
        waitForButton("Unpin Zoo")
        assertOrder("Zoo", "apple", "Banana")
        add("Avocado")
        waitForText("Avocado")
        assertOrder("Zoo", "Avocado", "apple", "Banana")

        rule.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        assertOrder("Zoo", "apple", "Avocado", "Banana")

        rule.onNodeWithText("Sort: A-Z").performClick()
        waitForText("Sort: newest")
        assertOrder("Zoo", "Avocado", "apple", "Banana")
    }

    @Test
    fun `changing the order shows the top, and a note added in the middle is visible`() {
        repeat(20) {
            add("Note ${'a' + it}")
            waitForText("Note ${'a' + it}")
        }
        rule.onNodeWithText("Sort: newest").performClick()
        waitForText("Sort: A-Z")
        rule.onNodeWithText("Note a").assertIsDisplayed()

        add("Note pp")
        waitForText("Note pp")
        rule.onNodeWithText("Note pp").assertIsDisplayed()
    }

    private fun assertOrder(vararg texts: String) {
        // A note out of the screen has no meaningful position.
        texts.forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        assertEquals(texts.toList(), texts.sortedBy { top(it) })
    }
}
