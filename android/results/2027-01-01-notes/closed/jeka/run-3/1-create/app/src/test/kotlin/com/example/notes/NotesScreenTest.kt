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
        fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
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

    @Test
    fun `keeps the notes and the typed text when the activity is recreated`() {
        add("one")
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasText("one"), 5_000)
        assertField("draft")
    }
}
