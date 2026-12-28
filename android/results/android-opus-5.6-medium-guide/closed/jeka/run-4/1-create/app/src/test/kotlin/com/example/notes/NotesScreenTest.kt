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

/** The whole application, from the screen to the database, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNodeWithContentDescription("Delete", substring = true).assertDoesNotExist()
    }

    @Test
    fun `shows the newest first and deletes the chosen note`() {
        add("Buy milk")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        add("Call Bob")
        compose.waitUntilExactlyOneExists(hasText("Call Bob"), TIMEOUT)
        assertTrue(top("Call Bob") < top("Buy milk"))

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasContentDescription("Delete Buy milk"), TIMEOUT)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `reveals an added note when the list is longer than the screen`() {
        repeat(20) {
            add("Note $it")
            compose.waitUntilExactlyOneExists(hasText("Note $it"), TIMEOUT)
            compose.onNodeWithText("Note $it").assertIsDisplayed()
        }
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun fieldText() = compose.onNodeWithContentDescription("New note")
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
