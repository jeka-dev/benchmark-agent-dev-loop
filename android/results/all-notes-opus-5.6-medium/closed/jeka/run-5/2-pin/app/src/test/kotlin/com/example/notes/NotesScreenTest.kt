package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun field() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun deleteButtons() =
        compose.onAllNodesWithContentDescription("Delete ", substring = true).fetchSemanticsNodes()

    private fun waitForNoteCount(count: Int) =
        compose.waitUntil(10_000) { deleteButtons().size == count }

    private fun add(text: String) {
        field().performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun `starts empty`() {
        field().assertIsDisplayed()
        assertEquals(0, deleteButtons().size)
    }

    @Test
    fun `adds a trimmed note and empties the field`() {
        add("  Buy milk  ")
        waitForNoteCount(1)
        compose.onNodeWithText("Buy milk").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        assertEquals(0, deleteButtons().size)
    }

    @Test
    fun `shows the newest first and deletes the chosen note`() {
        add("One")
        waitForNoteCount(1)
        add("Two")
        waitForNoteCount(2)
        assertTrue(top("Two") < top("One"))

        compose.onNodeWithContentDescription("Delete Two").performClick()
        waitForNoteCount(1)
        compose.onAllNodesWithText("Two").assertCountEquals(0)
        compose.onNodeWithText("One").assertIsDisplayed()
    }

    @Test
    fun `shows a note just added when the list is longer than the screen`() {
        val dao = (compose.activity.application as NotesApplication).database.noteDao()
        runBlocking { repeat(30) { dao.insert(Note(text = "Old $it")) } }
        compose.waitUntil(10_000) { deleteButtons().isNotEmpty() }
        add("Fresh")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Fresh").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Fresh").assertIsDisplayed()
    }

    private fun waitForDescription(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun insert(count: Int, pinned: Boolean = false) {
        val dao = (compose.activity.application as NotesApplication).database.noteDao()
        runBlocking { repeat(count) { dao.insert(Note(text = "Old $it", pinned = pinned)) } }
        waitForDescription("Delete Old ${count - 1}")
        compose.waitForIdle()
    }

    @Test
    fun `pins and unpins a note`() {
        add("One")
        waitForNoteCount(1)
        add("Two")
        waitForNoteCount(2)

        compose.onNodeWithContentDescription("Pin One").performClick()
        waitForDescription("Unpin One")
        compose.onAllNodesWithContentDescription("Pin One").assertCountEquals(0)
        assertTrue(top("One") < top("Two"))

        compose.onNodeWithContentDescription("Unpin One").performClick()
        waitForDescription("Pin One")
        compose.onAllNodesWithContentDescription("Unpin One").assertCountEquals(0)
        assertTrue(top("Two") < top("One"))
    }

    @Test
    fun `a note pinned from the top of a long list stays visible`() {
        insert(30)
        compose.onNodeWithContentDescription("Pin Old 27").performClick()
        waitForDescription("Unpin Old 27")
        compose.onNodeWithText("Old 27").assertIsDisplayed()
        assertTrue(top("Old 27") < top("Old 29"))
    }

    @Test
    fun `shows a note just added below more pinned notes than the screen holds`() {
        insert(30, pinned = true)
        add("Fresh")
        waitForDescription("Delete Fresh")
        compose.onNodeWithText("Fresh").assertIsDisplayed()
    }

    @Test
    fun `keeps the pinned note visible when adding to a long list`() {
        insert(30)
        compose.onNodeWithContentDescription("Pin Old 29").performClick()
        waitForDescription("Unpin Old 29")
        add("Fresh")
        waitForDescription("Delete Fresh")
        compose.onNodeWithText("Old 29").assertIsDisplayed()
        compose.onNodeWithText("Fresh").assertIsDisplayed()
    }
}
