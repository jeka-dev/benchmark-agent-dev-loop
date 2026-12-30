package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

/** Drives the whole application, from the activity to the database, on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() = (compose.activity.application as NotesApplication).database.close()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun addAndWait(text: String) {
        add(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `adds the trimmed note and empties the field`() {
        add("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), 5_000)
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertEquals("", fieldText())
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNode(hasContentDescription("Delete ", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `shows the newest first and deletes the chosen note`() {
        addAndWait("first")
        addAndWait("second")
        assertTrue(top("second") < top("first"))

        compose.onNodeWithContentDescription("Delete first").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("first").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("second").assertIsDisplayed()
    }

    @Test
    fun `a new note is visible when the list is longer than the screen`() {
        repeat(15) { addAndWait("note $it") }
        compose.onNodeWithText("note 14").assertIsDisplayed()
        compose.onNodeWithText("note 0").assertDoesNotExist()
    }

    private fun clickAndWait(description: String, expected: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription(expected), 5_000)
    }

    @Test
    fun `pins and unpins a note`() {
        addAndWait("first")
        addAndWait("second")

        clickAndWait("Pin first", "Unpin first")
        compose.onNodeWithContentDescription("Pin first").assertDoesNotExist()
        assertTrue(top("first") < top("second"))

        clickAndWait("Unpin first", "Pin first")
        assertTrue(top("second") < top("first"))
    }

    @Test
    fun `a note pinned from the top of a long list stays visible`() {
        repeat(15) { addAndWait("note $it") }
        clickAndWait("Pin note 12", "Unpin note 12")
        compose.onNodeWithText("note 12").assertIsDisplayed()
        assertTrue(top("note 12") < top("note 14"))
    }

    @Test
    fun `a new note is visible below many pinned notes`() {
        repeat(15) {
            addAndWait("note $it")
            // Once the list is scrolled, the pinned note leaves for the top, out of the screen
            compose.onNodeWithContentDescription("Pin note $it").performClick()
            compose.waitUntilDoesNotExist(hasContentDescription("Pin note $it"), 5_000)
        }
        addAndWait("new")
        compose.onNodeWithText("new").assertIsDisplayed()
    }

    @Test
    fun `the sort button shows the current order, and applies it to each group`() {
        listOf("banana", "Cherry", "apple", "Date").forEach { addAndWait(it) }
        clickAndWait("Pin Date", "Unpin Date")
        clickAndWait("Pin banana", "Unpin banana")
        assertOrder("Date", "banana", "apple", "Cherry")

        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), 5_000)
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertOrder("banana", "Date", "apple", "Cherry")

        compose.onNodeWithText("Sort: A-Z").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        assertOrder("Date", "banana", "apple", "Cherry")
    }

    private fun assertOrder(vararg texts: String) =
        assertEquals(texts.toList(), texts.sortedBy { top(it) })

    @Test
    fun `a new note is visible at its place in the alphabetical order`() {
        compose.onNodeWithText("Sort: newest").performClick()
        compose.waitUntilExactlyOneExists(hasText("Sort: A-Z"), 5_000)
        ('a'..'o').forEach { addAndWait("note $it") }
        compose.onNodeWithText("note o").assertIsDisplayed()
        addAndWait("note B")
        compose.onNodeWithText("note B").assertIsDisplayed()
    }
}
