package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Drives the whole application, from the activity to the database, on the JVM. */
@RunWith(RobolectricTestRunner::class)
class NotesScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() = ApplicationProvider.getApplicationContext<NotesApplication>().database.close()

    private val field get() = compose.onNodeWithContentDescription("New note")

    private fun fieldText() =
        field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun waitForNote(text: String) = waitForCount(text, 1)

    private fun waitForCount(text: String, count: Int) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }

    private fun add(text: String) {
        field.performTextInput(text)
        compose.onNodeWithText("Add").performClick()
    }

    private fun assertShownInOrder(vararg texts: String) {
        val tops = texts.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
    }

    private fun waitForButton(description: String, count: Int = 1) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == count
    }

    private fun pin(text: String) {
        compose.onNodeWithContentDescription("Pin $text").performClick()
        waitForButton("Unpin $text")
    }

    @Test
    fun startsEmpty() {
        waitForNote("No notes yet")
        assertEquals("", fieldText())
    }

    @Test
    fun addShowsTheTrimmedNoteAndEmptiesTheField() {
        add("  Buy milk  ")
        waitForNote("Buy milk")
        assertEquals("", fieldText())
        compose.onNodeWithContentDescription("Delete Buy milk").assertIsDisplayed()
    }

    @Test
    fun addDoesNothingWhenTheTextIsBlank() {
        waitForNote("No notes yet")
        add("   ")
        compose.waitForIdle()
        assertEquals("   ", fieldText())
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun showsTheNewestFirstAndDeletesTheChosenNote() {
        listOf("one", "two", "three").forEach { add(it); waitForNote(it) }
        assertShownInOrder("three", "two", "one")

        compose.onNodeWithContentDescription("Delete two").performClick()
        waitForCount("two", 0)
        compose.onNodeWithText("one").assertIsDisplayed()
        compose.onNodeWithText("three").assertIsDisplayed()
    }

    @Test
    fun aNewNoteIsVisibleWhenTheListIsScrolled() {
        (1..20).forEach { add("note $it"); waitForNote("note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        add("latest")
        waitForNote("latest")
        compose.onNodeWithText("latest").assertIsDisplayed()
    }

    @Test
    fun theDraftAndTheNotesSurviveRecreation() {
        add("Buy milk")
        waitForNote("Buy milk")
        field.performTextInput("draft")
        compose.activityRule.scenario.recreate()
        waitForNote("Buy milk")
        assertEquals("draft", fieldText())
    }

    @Test
    fun pinningMovesTheNoteFirstAndUnpinningMovesItBack() {
        listOf("one", "two", "three").forEach { add(it); waitForNote(it) }

        pin("one")
        compose.onNodeWithContentDescription("Pin one").assertDoesNotExist()
        assertShownInOrder("one", "three", "two")

        compose.onNodeWithContentDescription("Unpin one").performClick()
        waitForButton("Pin one")
        compose.onNodeWithContentDescription("Unpin one").assertDoesNotExist()
        assertShownInOrder("three", "two", "one")
    }

    @Test
    fun aNotePinnedFromTheTopOfALongListStaysVisible() {
        (1..20).forEach { add("note $it"); waitForNote("note $it") }
        pin("note 18")
        compose.onNodeWithText("note 18").assertIsDisplayed()
        compose.onNodeWithText("note 20").assertIsDisplayed()
        assertShownInOrder("note 18", "note 20")
    }

    @Test
    fun aNewNoteIsVisibleBelowManyPinnedNotes() {
        (1..12).forEach {
            add("note $it")
            waitForNote("note $it")
            // Once pinned, it may be above the visible part of the list: only wait for it to leave its place.
            compose.onNodeWithContentDescription("Pin note $it").performClick()
            waitForButton("Pin note $it", count = 0)
        }
        add("latest")
        waitForNote("latest")
        compose.onNodeWithText("latest").assertIsDisplayed()
    }

    @Test
    fun theSortButtonSwitchesTheOrderWhichSurvivesRecreation() {
        waitForNote("Sort: newest")
        listOf("banana", "Cherry", "apple").forEach { add(it); waitForNote(it) }
        pin("Cherry")
        assertShownInOrder("Cherry", "apple", "banana")
        add("aardvark")
        waitForNote("aardvark")
        add("Zebra")
        waitForNote("Zebra")
        assertShownInOrder("Cherry", "Zebra", "aardvark", "apple", "banana")

        compose.onNodeWithText("Sort: newest").performClick()
        waitForNote("Sort: A-Z")
        compose.onNodeWithText("Sort: newest").assertDoesNotExist()
        assertShownInOrder("Cherry", "aardvark", "apple", "banana", "Zebra")

        compose.activityRule.scenario.recreate()
        waitForNote("Sort: A-Z")
        assertShownInOrder("Cherry", "aardvark", "apple", "banana", "Zebra")

        compose.onNodeWithText("Sort: A-Z").performClick()
        waitForNote("Sort: newest")
        assertShownInOrder("Cherry", "Zebra", "aardvark", "apple", "banana")
    }

    @Test
    fun aNewNoteIsVisibleAtItsAlphabeticalPlace() {
        waitForNote("Sort: newest")
        compose.onNodeWithText("Sort: newest").performClick()
        waitForNote("Sort: A-Z")
        (10..29).forEach { add("note $it"); waitForNote("note $it") }
        listOf("zebra", "aardvark").forEach {
            add(it)
            waitForNote(it)
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun changingTheOrderShowsTheTopOfTheList() {
        (10..29).forEach { add("note $it"); waitForNote("note $it") }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        compose.onNodeWithText("Sort: newest").performClick()
        waitForNote("Sort: A-Z")
        compose.onNodeWithText("note 10").assertIsDisplayed()
        compose.onNodeWithText("note 11").assertIsDisplayed()
    }
}
