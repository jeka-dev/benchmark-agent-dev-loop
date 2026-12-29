package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
}
