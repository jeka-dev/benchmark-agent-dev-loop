package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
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
    fun `adds a note then empties the field`() {
        add("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete Buy milk"), TIMEOUT)
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        assertFieldContains("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        assertFieldContains("   ")
        compose.onNodeWithContentDescription("Delete ", substring = true).assertDoesNotExist()
    }

    @Test
    fun `shows the newest first, and deletes the chosen note`() {
        add("Buy milk")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), TIMEOUT)
        add("Call Bob")
        compose.waitUntilExactlyOneExists(hasText("Call Bob"), TIMEOUT)
        assertTrue(top("Call Bob") < top("Buy milk"))

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `shows the note just added when the list is longer than the screen`() {
        for (i in 1..15) {
            add("Note $i")
            compose.waitUntilExactlyOneExists(hasContentDescription("Delete Note $i"), TIMEOUT)
            compose.onNodeWithText("Note $i").assertIsDisplayed()
        }
    }

    @Test
    fun `pins a note, which goes first, then unpins it`() {
        for (text in listOf("Buy milk", "Call Bob")) {
            add(text)
            compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)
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
    fun `shows the note just added when the pinned ones fill the screen`() {
        for (i in 1..12) {
            add("Note $i")
            compose.waitUntilExactlyOneExists(hasContentDescription("Pin Note $i"), TIMEOUT)
            compose.onNodeWithContentDescription("Pin Note $i").performClick()
            compose.waitUntilExactlyOneExists(hasContentDescription("Unpin Note $i"), TIMEOUT)
        }
        add("Last")
        compose.waitUntilExactlyOneExists(hasText("Last"), TIMEOUT)
        compose.onNodeWithText("Last").assertIsDisplayed()
    }

    @Test
    fun `switches the order, and shows the current one`() {
        for (text in listOf("banana", "Cherry", "apple")) {
            add(text)
            compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)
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
    fun `goes back to the top when the order changes`() {
        for (i in 10..25) {
            add("Note $i")
            compose.waitUntilExactlyOneExists(hasContentDescription("Delete Note $i"), TIMEOUT)
        }
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), TIMEOUT)
        compose.onNodeWithText("Note 10").assertIsDisplayed()

        // In this order, the note just added is the last one.
        add("Zoo")
        compose.waitUntilExactlyOneExists(hasText("Zoo"), TIMEOUT)
        compose.onNodeWithText("Zoo").assertIsDisplayed()
    }

    /** As on a rotation, or when Android restores the application after having stopped its process. */
    @Test
    fun `keeps the text being typed when the activity is recreated`() {
        compose.onNodeWithContentDescription("New note").performTextInput("  Not added yet")
        repeat(2) {
            compose.activityRule.scenario.recreate()
            assertFieldContains("  Not added yet")
        }
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun assertFieldContains(text: String) {
        compose.onNodeWithContentDescription("New note")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
