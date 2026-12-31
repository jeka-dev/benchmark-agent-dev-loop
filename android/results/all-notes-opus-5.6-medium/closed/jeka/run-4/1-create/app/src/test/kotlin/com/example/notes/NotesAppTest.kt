package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application: activity, screen, view model and Room. */
@RunWith(AndroidJUnit4::class)
class NotesAppTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() = (compose.activity.application as NotesApplication).database.close()

    @Test
    fun `adds trimmed notes, the newest first, and empties the field`() {
        waitForText("No notes yet")
        add("  Buy milk ")
        waitForText("Buy milk")
        assertEquals("", fieldText())

        add("Call Bob")
        waitForText("Call Bob")
        val newest = compose.onNodeWithText("Call Bob").getUnclippedBoundsInRoot()
        val oldest = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(newest.top < oldest.top)
    }

    @Test
    fun `does nothing when the text is blank`() {
        waitForText("No notes yet")
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        waitForText("Buy milk")
        add("Call Bob")
        waitForText("Call Bob")

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        waitForText("Buy milk", count = 0)
        compose.onNodeWithText("Call Bob").assertIsDisplayed()
    }

    @Test
    fun `shows the added note when the list is longer than the screen`() {
        repeat(20) {
            add("Note $it")
            waitForText("Note $it")
            compose.onNodeWithText("Note $it").assertIsDisplayed()
        }
    }

    private fun add(text: String) {
        compose.onNodeWithContentDescription("New note").performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun fieldText() = compose.onNodeWithContentDescription("New note")
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun waitForText(text: String, count: Int = 1) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }
}
