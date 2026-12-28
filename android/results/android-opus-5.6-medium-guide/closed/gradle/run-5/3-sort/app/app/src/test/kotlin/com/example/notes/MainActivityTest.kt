package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole application, from the screen to Room, on the JVM with Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun assertField(text: String) {
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private fun typeAndAdd(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun add(text: String) {
        typeAndAdd(text)
        compose.waitUntilExactlyOneExists(hasContentDescription("Delete $text"), 5_000)
    }

    @Test
    fun startsEmpty() {
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)
        assertField("")
    }

    @Test
    fun addsATrimmedNoteAndEmptiesTheField() {
        typeAndAdd("  Buy milk ")
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), 5_000)
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
        assertField("")
    }

    @Test
    fun ignoresBlankText() {
        typeAndAdd("   ")
        compose.waitUntilExactlyOneExists(hasText("No notes yet"), 5_000)
        assertField("   ")
    }

    @Test
    fun showsTheNewestFirstAndDeletesTheChosenNote() {
        add("Buy milk")
        add("Call Ann")
        val newest = compose.onNodeWithText("Call Ann").getUnclippedBoundsInRoot()
        val oldest = compose.onNodeWithText("Buy milk").getUnclippedBoundsInRoot()
        assertTrue(newest.bottom <= oldest.top)

        compose.onNodeWithContentDescription("Delete Buy milk").performClick()
        compose.waitUntilDoesNotExist(hasText("Buy milk"), 5_000)
        compose.onNodeWithText("Call Ann").assertIsDisplayed()
    }

    @Test
    fun revealsANoteAddedWhileTheListIsScrolled() {
        repeat(20) { add("Note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("Latest")
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun keepsTheDraftAndTheNotesWhenRecreated() {
        add("Buy milk")
        field.performTextInput("Draft")
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasText("Buy milk"), 5_000)
        assertField("Draft")
    }

    private fun click(description: String) =
        compose.onNodeWithContentDescription(description).performClick()

    private fun waitFor(description: String) =
        compose.waitUntilExactlyOneExists(hasContentDescription(description), 5_000)

    private fun assertAbove(first: String, second: String) {
        val top = compose.onNodeWithText(first).getUnclippedBoundsInRoot()
        val bottom = compose.onNodeWithText(second).getUnclippedBoundsInRoot()
        assertTrue("$first above $second", top.bottom <= bottom.top)
    }

    @Test
    fun pinsAndUnpinsANote() {
        add("Buy milk")
        add("Call Ann")

        click("Pin Buy milk")
        waitFor("Unpin Buy milk")
        compose.onNodeWithContentDescription("Pin Buy milk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Call Ann").assertIsDisplayed()
        assertAbove("Buy milk", "Call Ann")

        click("Unpin Buy milk")
        waitFor("Pin Buy milk")
        assertAbove("Call Ann", "Buy milk")
    }

    @Test
    fun staysAtTheTopWhenANoteIsPinnedOrUnpinned() {
        repeat(20) { add("Note $it") }
        click("Pin Note 15")
        waitFor("Unpin Note 15")
        compose.onNodeWithText("Note 15").assertIsDisplayed()

        click("Unpin Note 15")
        waitFor("Pin Note 15")
        compose.onNodeWithText("Note 19").assertIsDisplayed()
    }

    @Test
    fun revealsANoteAddedBelowManyPinnedNotes() {
        val dao = (compose.activity.application as NotesApplication).database.noteDao()
        runBlocking { repeat(20) { dao.insert(Note(text = "Note $it", pinned = true)) } }
        waitFor("Unpin Note 19")
        typeAndAdd("Latest")
        waitFor("Delete Latest")
        compose.onNodeWithText("Latest").assertIsDisplayed()
    }

    private fun pressSort(current: String, next: String) {
        compose.onNodeWithText(current).performClick()
        compose.waitUntilExactlyOneExists(hasText(next), 5_000)
        compose.onNodeWithText(current).assertDoesNotExist()
    }

    @Test
    fun theSortButtonSwitchesTheOrder() {
        compose.waitUntilExactlyOneExists(hasText("Sort: newest"), 5_000)
        for (text in listOf("banana", "apple", "Cherry")) add(text)
        assertAbove("Cherry", "apple")
        assertAbove("apple", "banana")

        pressSort("Sort: newest", "Sort: A-Z")
        assertAbove("apple", "banana")
        assertAbove("banana", "Cherry")

        pressSort("Sort: A-Z", "Sort: newest")
        assertAbove("Cherry", "apple")
    }

    @Test
    fun showsTheStartOfTheListWhenTheOrderChanges() {
        repeat(20) { add("Note ${'a' + it}") }
        pressSort("Sort: newest", "Sort: A-Z")
        compose.onNodeWithText("Note a").assertIsDisplayed()
    }

    @Test
    fun revealsANoteAddedAtTheEndOfTheAlphabeticalOrder() {
        repeat(20) { add("Note ${'a' + it}") }
        pressSort("Sort: newest", "Sort: A-Z")
        typeAndAdd("Zebra")
        waitFor("Delete Zebra")
        compose.onNodeWithText("Zebra").assertIsDisplayed()
    }
}
