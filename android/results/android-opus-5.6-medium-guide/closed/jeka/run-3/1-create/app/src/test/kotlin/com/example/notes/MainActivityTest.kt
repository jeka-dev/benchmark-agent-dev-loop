package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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

/** The whole application, from the screen to the database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @After
    fun closeDatabase() {
        (rule.activity.application as NotesApplication).database.close()
    }

    private fun type(text: String) = rule.onNodeWithContentDescription("New note").performTextInput(text)

    private fun clickAdd() = rule.onNodeWithText("Add").performClick()

    private fun add(text: String) {
        type(text)
        clickAdd()
        rule.waitUntilExactlyOneExists(hasContentDescription("Delete ${text.trim()}"), TIMEOUT)
    }

    private fun fieldContent() = rule.onNodeWithContentDescription("New note").fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun assertNoteCount(count: Int) =
        rule.onAllNodesWithContentDescription("Delete ", substring = true).assertCountEquals(count)

    @Test
    fun `starts without any note`() {
        rule.onNodeWithContentDescription("New note").assertIsDisplayed()
        assertEquals("", fieldContent())
        assertNoteCount(0)
    }

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk ")
        rule.onNodeWithText("Buy milk").assertIsDisplayed()
        assertEquals("", fieldContent())
        assertNoteCount(1)
    }

    @Test
    fun `does nothing when the text is blank`() {
        type("   ")
        clickAdd()
        assertEquals("   ", fieldContent())
        // Inserted after, so a blank note would be there too
        add("Buy milk")
        assertNoteCount(1)
    }

    @Test
    fun `shows the newest note on top`() {
        add("First")
        add("Second")
        val first = rule.onNodeWithText("First").getUnclippedBoundsInRoot()
        val second = rule.onNodeWithText("Second").getUnclippedBoundsInRoot()
        assertTrue(second.top < first.top)
    }

    @Test
    fun `shows a note just added to a list longer than the screen`() {
        repeat(20) { add("Note $it") }
        rule.onNodeWithText("Note 19").assertIsDisplayed()
    }

    @Test
    fun `deletes the note`() {
        add("Buy milk")
        add("Call Bob")
        rule.onNodeWithContentDescription("Delete Buy milk").performClick()
        rule.waitUntilDoesNotExist(hasText("Buy milk"), TIMEOUT)
        rule.onNodeWithText("Call Bob").assertIsDisplayed()
        assertNoteCount(1)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
