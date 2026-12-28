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

    @Test
    fun `pins and unpins a note`() {
        listOf("Buy milk", "Call Bob").forEach {
            add(it)
            compose.waitUntilExactlyOneExists(hasText(it), TIMEOUT)
        }
        compose.onNodeWithContentDescription("Pin Buy milk").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Buy milk"), TIMEOUT)
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Bob").assertIsDisplayed()
        assertTrue(top("Buy milk") < top("Call Bob"))

        compose.onNodeWithContentDescription("Unpin Buy milk").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Pin Buy milk"), TIMEOUT)
        assertTrue(top("Call Bob") < top("Buy milk"))
    }

    @Test
    fun `an added note leaves the pinned ones in sight`() {
        add("Pinned")
        compose.waitUntilExactlyOneExists(hasText("Pinned"), TIMEOUT)
        compose.onNodeWithContentDescription("Pin Pinned").performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Pinned"), TIMEOUT)
        repeat(20) {
            add("Note $it")
            compose.waitUntilExactlyOneExists(hasText("Note $it"), TIMEOUT)
            compose.onNodeWithText("Note $it").assertIsDisplayed()
            compose.onNodeWithText("Pinned").assertIsDisplayed()
        }
    }

    @Test
    fun `the sort button shows the current order and applies it`() {
        listOf("banana", "Cherry", "apple").forEach {
            add(it)
            compose.waitUntilExactlyOneExists(hasText(it), TIMEOUT)
        }
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertTrue(top("apple") < top("banana") && top("banana") < top("Cherry"))

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), TIMEOUT)
        assertTrue(top("apple") < top("Cherry") && top("Cherry") < top("banana"))
    }

    @Test
    fun `shows the top of the list when the order changes, and reveals a note added in the middle`() {
        ('a'..'t').forEach {
            add("$it note")
            compose.waitUntilExactlyOneExists(hasText("$it note"), TIMEOUT)
        }
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.waitUntilExactlyOneExists(hasText("a note"), TIMEOUT)
        compose.onNodeWithText("a note").assertIsDisplayed()

        add("S new")
        compose.waitUntilExactlyOneExists(hasText("S new"), TIMEOUT)
        compose.waitForIdle()
        compose.onNodeWithText("S new").assertIsDisplayed()
    }

    /** As when the phone is rotated: the activity is destroyed, then created again from its saved state. */
    @Test
    fun `keeps the text being typed when the activity is recreated`() {
        compose.onNodeWithContentDescription("New note").performTextInput("Buy mi")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals("Buy mi", fieldText())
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
