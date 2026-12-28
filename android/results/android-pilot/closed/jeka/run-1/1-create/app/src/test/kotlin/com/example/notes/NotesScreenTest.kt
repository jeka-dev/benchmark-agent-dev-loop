package com.example.notes

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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

/** Tests the whole application, from its screen to its database, on the JVM. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun clickAdd() = compose.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        field.performTextInput(text)
        clickAdd()
        compose.waitUntil(5_000) { count(text.trim()) == 1 }
    }

    private fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun `adds the trimmed text and empties the field`() {
        add("  Buy milk ")
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        field.assertTextEquals("")
    }

    @Test
    fun `does nothing when the text is blank`() {
        field.performTextInput("   ")
        clickAdd()
        field.assertTextEquals("   ")
        add("Buy milk")
        compose.onAllNodesWithContentDescription("Delete", substring = true).assertCountEquals(1)
    }

    @Test
    fun `shows the newest first`() {
        add("one")
        add("two")
        assertTrue(top("two") < top("one"))
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        add("Call Bob")
        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntil(5_000) { count("Buy milk") == 0 }
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `scrolls to the note just added`() {
        (1..30).forEach { add("note $it") }
        compose.onNodeWithText("note 30").assertIsDisplayed()
    }

    @Test
    fun `keeps the notes and the text being typed when recreated`() {
        add("Buy milk")
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntil(5_000) { count("Buy milk") == 1 }
        field.assertTextEquals("draft")
    }
}
