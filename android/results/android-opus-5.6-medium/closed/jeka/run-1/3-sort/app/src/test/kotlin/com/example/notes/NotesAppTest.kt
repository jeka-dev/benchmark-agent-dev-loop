package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, run on the JVM by Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun addAndWait(text: String) {
        add(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)
    }

    private fun top(text: String) =
        compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun `starts empty`() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)
    }

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete Buy milk"), 5_000)
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `lists the newest first and deletes the chosen note`() {
        listOf("one", "two", "three").forEach(::addAndWait)
        assertTrue(top("three") < top("two") && top("two") < top("one"))

        compose.onNodeWithContentDescription("Delete two").performClick()
        compose.waitUntilDoesNotExist(hasText("two"), 5_000)
        compose.onNodeWithText("one").assertIsDisplayed()
        compose.onNodeWithText("three").assertIsDisplayed()
    }

    @Test
    fun `pins a note above the newer ones, then unpins it`() {
        listOf("one", "two").forEach(::addAndWait)
        compose.onNodeWithContentDescription("Pin one").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin one"), 5_000)
        compose.onNodeWithContentDescription("Pin two").assertIsDisplayed()
        assertTrue(top("one") < top("two"))

        compose.onNodeWithContentDescription("Unpin one").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin one"), 5_000)
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `the sort button switches the order and shows the current one`() {
        listOf("banana", "apple", "Cherry").forEach(::addAndWait)
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), 5_000)
        assertTrue(top("apple") < top("banana") && top("banana") < top("Cherry"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        assertTrue(top("Cherry") < top("apple") && top("apple") < top("banana"))
    }

    @Test
    fun `does not scroll when a note is pinned or unpinned`() {
        (1..15).forEach { addAndWait("note $it") }
        compose.onNodeWithContentDescription("Pin note 13").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin note 13"), 5_000)
        compose.onNodeWithText("note 13").assertIsDisplayed()

        compose.onNodeWithContentDescription("Unpin note 13").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin note 13"), 5_000)
        compose.onNodeWithText("note 15").assertIsDisplayed()
    }

    @Test
    fun `shows the note just added when the list is longer than the screen`() {
        (1..15).forEach { addAndWait("note $it") }
        compose.onNodeWithText("note 15").assertIsDisplayed()
    }
}
