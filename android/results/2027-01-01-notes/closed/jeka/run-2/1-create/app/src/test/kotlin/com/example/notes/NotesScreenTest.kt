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

/** The whole application, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk  ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        assertEquals("", fieldText())
    }

    @Test
    fun `shows the newest first, and deletes`() {
        addAndWait("Buy milk")
        addAndWait("Call Bob")
        assertTrue(top("Call Bob") < top("Buy milk"))

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNode(hasContentDescription("Delete ", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `shows the note just added when the list is longer than the screen`() {
        (1..20).forEach { addAndWait("Note $it") }
        compose.onNodeWithText("Note 20").assertIsDisplayed()
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun addAndWait(text: String) {
        add(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), TIMEOUT)
    }

    private fun fieldText() = compose.onNodeWithContentDescription("New note").fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun top(text: String) =
        compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
