package com.example.notes

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to the database. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `starts empty`() {
        waitForNotes()
        rule.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun `adds trimmed notes, the newest first, and empties the field`() {
        add("  Buy milk  ")
        waitForNotes("Buy milk")
        field().assertTextEquals("")
        add("Call Bob")
        waitForNotes("Call Bob", "Buy milk")
    }

    @Test
    fun `does nothing when the text is blank`() {
        add("   ")
        field().assertTextEquals("   ")
        rule.waitForIdle()
        assertEquals(emptyList<String>(), shownNotes())
    }

    @Test
    fun `deletes the note of the button`() {
        add("Buy milk")
        add("Call Bob")
        waitForNotes("Call Bob", "Buy milk")
        rule.onNodeWithContentDescription("Delete Buy milk").performClick()
        waitForNotes("Call Bob")
    }

    @Test
    fun `pins and unpins the note of the button`() {
        add("One")
        add("Two")
        add("Three")
        waitForNotes("Three", "Two", "One")
        rule.onNodeWithContentDescription("Pin One").performClick()
        waitForNotes("One", "Three", "Two")
        rule.onNodeWithContentDescription("Pin One").assertDoesNotExist()
        rule.onNodeWithContentDescription("Unpin One").performClick()
        waitForNotes("Three", "Two", "One")
        rule.onNodeWithContentDescription("Pin One").assertIsDisplayed()
    }

    @Test
    fun `switches the order with the button, and keeps it when the activity is recreated`() {
        waitForNotes()
        rule.onNodeWithText("Sort: newest").assertIsDisplayed()
        listOf("banana", "Cherry", "apple", "Date").forEach(::add)
        waitForNotes("Date", "apple", "Cherry", "banana")
        rule.onNodeWithText("Sort: newest").performClick()
        waitForNotes("apple", "banana", "Cherry", "Date")
        rule.onNodeWithText("Sort: A-Z").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pin Cherry").performClick()
        waitForNotes("Cherry", "apple", "banana", "Date")
        rule.activityRule.scenario.recreate()
        waitForNotes("Cherry", "apple", "banana", "Date")
        rule.onNodeWithText("Sort: A-Z").performClick()
        waitForNotes("Cherry", "Date", "apple", "banana")
        rule.onNodeWithText("Sort: newest").assertIsDisplayed()
    }

    @Test
    fun `shows the top of the list when the order changes`() {
        repeat(30) { add("Note ${it + 10}") }
        rule.waitUntil(TIMEOUT) { "Note 39" in shownNotes() }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(29)
        rule.onNodeWithText("Sort: newest").performClick()
        rule.waitUntil(TIMEOUT) { shownNotes().firstOrNull() == "Note 10" }
        rule.onNodeWithText("Note 10").assertIsDisplayed()
    }

    @Test
    fun `stays at the top of the list when a note is pinned, then unpinned`() {
        repeat(30) { add("Note $it") }
        rule.waitUntil(TIMEOUT) { shownNotes().first() == "Note 29" }
        rule.onNodeWithContentDescription("Pin Note 28").performClick()
        rule.waitUntil(TIMEOUT) { shownNotes().first() == "Note 28" }
        rule.onNodeWithText("Note 28").assertIsDisplayed()
        rule.onNodeWithContentDescription("Unpin Note 28").performClick()
        rule.waitUntil(TIMEOUT) { shownNotes().take(2) == listOf("Note 29", "Note 28") }
        rule.onNodeWithText("Note 29").assertIsDisplayed()
    }

    @Test
    fun `shows the new note when the pinned ones fill the screen`() {
        repeat(20) {
            add("Note $it")
            rule.waitUntil(TIMEOUT) { "Note $it" in shownNotes() }
            rule.onNodeWithContentDescription("Pin Note $it").performClick()
        }
        add("Newest")
        rule.waitUntil(TIMEOUT) { "Newest" in shownNotes() }
        rule.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `shows the new note when the list is scrolled`() {
        repeat(30) { add("Note $it") }
        rule.waitUntil(TIMEOUT) { "Note 29" in shownNotes() }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(29)
        add("Newest")
        rule.waitUntil(TIMEOUT) { "Newest" in shownNotes() }
        rule.onNodeWithText("Newest").assertIsDisplayed()
    }

    @Test
    fun `keeps the notes and the text being typed when the activity is recreated`() {
        add("Buy milk")
        waitForNotes("Buy milk")
        field().performTextInput("Draft")
        rule.activityRule.scenario.recreate()
        waitForNotes("Buy milk")
        field().assertTextEquals("Draft")
    }

    private fun field() = rule.onNodeWithContentDescription("New note")

    private fun add(text: String) {
        field().performTextInput(text)
        rule.onNodeWithText("Add").performClick()
    }

    private fun waitForNotes(vararg texts: String) {
        rule.waitUntil(TIMEOUT) {
            shownNotes() == texts.toList() && (texts.isNotEmpty() || isShown("No notes yet"))
        }
    }

    private fun isShown(text: String) = rule.onAllNodes(
        hasText(text),
    ).fetchSemanticsNodes().isNotEmpty()

    /** The texts of the notes, from top to bottom, taken from their delete buttons. */
    private fun shownNotes(): List<String> = rule
        .onAllNodes(SemanticsMatcher("is a delete button") { it.description().startsWith("Delete ") })
        .fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .map { it.description().removePrefix("Delete ") }

    private fun SemanticsNode.description() =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty()

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
