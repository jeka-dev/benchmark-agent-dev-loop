package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database, with Robolectric. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    @Test
    fun `adds notes, the newest first, and empties the field`() {
        add("  Buy milk ")
        awaitCount("Buy milk", 1)
        field.assert(hasDraft(""))

        add("Call Bob")
        awaitCount("Call Bob", 1)
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        field.assert(hasDraft("   "))
        // A note added next is alone in the list
        field.performTextInput("Only one")
        compose.onNodeWithText("Add").performClick()
        awaitCount("Only one", 1)
        compose.onAllNodes(isDeleteButton).fetchSemanticsNodes().let { assertTrue(it.size == 1) }
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        add("Call Bob")
        awaitCount("Buy milk", 1)
        awaitCount("Call Bob", 1)
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        awaitCount("Buy milk", 0)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `shows a new note even when the list is longer than the screen`() {
        (1..30).forEach {
            add("Note $it")
            awaitCount("Note $it", 1)
        }
        compose.onNodeWithText("Note 30").assertIsDisplayed()
    }

    private val isDeleteButton = SemanticsMatcher("is a delete button") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith("Delete ") }
    }

    private fun hasDraft(text: String) = SemanticsMatcher("contains exactly '$text'") {
        it.config.getOrNull(SemanticsProperties.EditableText)?.text == text
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun awaitCount(text: String, count: Int) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
}
