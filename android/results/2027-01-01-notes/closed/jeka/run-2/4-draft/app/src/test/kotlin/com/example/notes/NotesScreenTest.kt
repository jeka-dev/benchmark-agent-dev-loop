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

    @Test
    fun `pins and unpins`() {
        addAndWait("Buy milk")
        addAndWait("Call Bob")

        clickAndWait("Pin Buy milk", "Unpin Buy milk")
        assertTrue(top("Buy milk") < top("Call Bob"))
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()

        clickAndWait("Unpin Buy milk", "Pin Buy milk")
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `stays at the top of a long list when a note is pinned or unpinned`() {
        (1..20).forEach { addAndWait("Note $it") }

        clickAndWait("Pin Note 18", "Unpin Note 18")
        compose.onNodeWithText("Note 18").assertIsDisplayed()
        assertTrue(top("Note 18") < top("Note 20"))

        compose.onNodeWithContentDescription("Unpin Note 18").performClick()
        compose.waitUntil(TIMEOUT) { top("Note 20") < top("Note 18") }
        compose.onNodeWithText("Note 20").assertIsDisplayed()
    }

    @Test
    fun `shows the note just added below many pinned notes`() {
        (1..15).forEach {
            addAndWait("Note $it")
            // Once pinned, it goes to the top, which may be out of the screen
            compose.onNodeWithContentDescription("Pin Note $it").performClick()
            compose.waitUntilDoesNotExist(hasContentDescription("Pin Note $it"), TIMEOUT)
        }
        addAndWait("Last")
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    @Test
    fun `switches the order, from the top of the list`() {
        (1..9).forEach { addAndWait("b$it") }
        addAndWait("A")
        addAndWait("c")
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        compose.onNodeWithText("A").assertIsDisplayed()
        assertTrue(top("A") < top("b1"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
        compose.onNodeWithText("c").assertIsDisplayed()
        assertTrue(top("c") < top("A"))
    }

    private fun clickAndWait(description: String, expected: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription(expected), TIMEOUT)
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
