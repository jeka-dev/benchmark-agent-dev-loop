package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, with its database, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private val anyDeleteButton = hasContentDescription("Delete ", substring = true)

    private fun assertField(text: String) {
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete ${text.trim()}"), 5_000)
    }

    @Test
    fun `adds the trimmed text, and empties the field`() {
        add("  Buy milk ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        field.performTextInput("   ")
        compose.onNodeWithText("Add").performClick()
        compose.waitForIdle()
        assertField("   ")
        compose.onNode(anyDeleteButton).assertDoesNotExist()
    }

    @Test
    fun `shows the newest first`() {
        add("one")
        add("two")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `shows the note just added when the list is longer than the screen`() {
        repeat(20) { add("note $it") }
        compose.onNodeWithText("note 19").assertIsDisplayed()
    }

    @Test
    fun `deletes the note of the button`() {
        add("one")
        add("two")
        compose.onNodeWithContentDescription("Delete one").performClick()
        compose.waitUntilDoesNotExist(hasText("one"), 5_000)
        compose.onNodeWithText("two").assertIsDisplayed()
        assertEquals(1, compose.onAllNodes(anyDeleteButton).fetchSemanticsNodes().size)
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun click(description: String, thenShown: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription(thenShown), 5_000)
        compose.onNodeWithContentDescription(description).assertDoesNotExist()
    }

    @Test
    fun `pins and unpins the note of the button`() {
        add("one")
        add("two")
        click("Pin one", thenShown = "Unpin one")
        compose.onNodeWithContentDescription("Pin two").assertIsDisplayed()
        assertTrue(top("one") < top("two"))
        click("Unpin one", thenShown = "Pin one")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `shows the note just added when the pinned notes fill the screen`() {
        repeat(12) {
            add("pinned $it")
            // Once pinned, it may be above the visible part of the list
            compose.onNodeWithContentDescription("Pin pinned $it").performClick()
            compose.waitUntilDoesNotExist(hasContentDescription("Pin pinned $it"), 5_000)
        }
        add("last")
        compose.onNodeWithText("last").assertIsDisplayed()
    }

    private fun switchSort(from: String, to: String) {
        compose.onNodeWithText(from).performClick()
        compose.waitUntilExactlyOneExists(hasText(to), 5_000)
        compose.onNodeWithText(from).assertDoesNotExist()
    }

    @Test
    fun `switches the order with the sort button`() {
        listOf("banana", "Apple", "cherry").forEach { add(it) }
        switchSort("Sort: newest", "Sort: A-Z")
        assertTrue(top("Apple") < top("banana"))
        assertTrue(top("banana") < top("cherry"))
        switchSort("Sort: A-Z", "Sort: newest")
        assertTrue(top("cherry") < top("Apple"))
        assertTrue(top("Apple") < top("banana"))
    }

    @Test
    fun `in alphabetical order, shows the note just added at the end of a long list`() {
        switchSort("Sort: newest", "Sort: A-Z")
        repeat(20) { add("note $it") }
        add("zoo")
        compose.onNodeWithText("zoo").assertIsDisplayed()
        // Another order shows the list from its start
        switchSort("Sort: A-Z", "Sort: newest")
        compose.onNodeWithText("zoo").assertIsDisplayed()
        switchSort("Sort: newest", "Sort: A-Z")
        compose.onNodeWithText("note 0").assertIsDisplayed()
    }

    @Test
    fun `stays at the top of a long list when its first note is unpinned`() {
        add("first")
        click("Pin first", thenShown = "Unpin first")
        repeat(20) { add("note $it") }
        compose.onNodeWithContentDescription("Unpin first").performClick()
        compose.waitUntilDoesNotExist(hasContentDescription("Unpin first"), 5_000)
        compose.onNodeWithText("note 19").assertIsDisplayed()
    }

    @Test
    fun `keeps the notes and the typed text when the activity is recreated`() {
        add("one")
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasText("one"), 5_000)
        assertField("draft")
    }
}
