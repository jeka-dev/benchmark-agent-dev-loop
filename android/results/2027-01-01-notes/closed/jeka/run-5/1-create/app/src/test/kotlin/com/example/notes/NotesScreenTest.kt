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
}
