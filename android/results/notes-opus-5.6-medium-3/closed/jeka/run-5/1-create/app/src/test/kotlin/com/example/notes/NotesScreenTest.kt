package com.example.notes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun add(text: String) {
        field().performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForNote(text: String) = compose.waitUntil(5_000) { count(text) == 1 }

    private fun count(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
}
