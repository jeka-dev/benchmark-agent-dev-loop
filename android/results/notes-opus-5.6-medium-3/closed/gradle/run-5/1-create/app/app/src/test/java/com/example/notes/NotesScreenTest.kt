package com.example.notes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
        val tops = listOf("three", "two", "one")
            .map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)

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
}
