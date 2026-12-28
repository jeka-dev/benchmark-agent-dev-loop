package com.example.notes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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

/** The whole application, from the screen to the database. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun deleteButtons() = compose.onAllNodesWithContentDescription("Delete ", substring = true)

    private fun waitForNotes(count: Int) = compose.waitUntil(10_000) {
        deleteButtons().fetchSemanticsNodes().size == count
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun addsListsAndDeletesNotes() {
        deleteButtons().assertCountEquals(0)

        add("  Buy milk ")
        waitForNotes(1)
        field.assertTextEquals("")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()

        add("Call Bob")
        waitForNotes(2)
        val newest = compose.onNodeWithText("Call Bob").fetchSemanticsNode().positionInRoot.y
        val oldest = compose.onNodeWithText("Buy milk").fetchSemanticsNode().positionInRoot.y
        assertTrue("The newest note must be above", newest < oldest)

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        waitForNotes(1)
        compose.onNodeWithText("Buy milk").assertDoesNotExist()
        compose.onNodeWithText("Call Bob").assertIsDisplayed()

        // Leaves the text as it is, and adds nothing
        add("   ")
        compose.waitForIdle()
        field.assertTextEquals("   ")
        deleteButtons().assertCountEquals(1)
    }
}
